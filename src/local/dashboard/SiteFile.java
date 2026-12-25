package local.dashboard;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The file that goes from the contractor's COBIT to the engineer's ARLU and back: the rate list of a finalised contract,
 * and then the same with the measurements in it. The same class is in both apps, so change it in both.
 * It comes from outside, so whatever does not hold is refused as a whole.
 */
final class SiteFile {
    private static final int VERSION=2, ITEMS=2000, ROWS=20000;
    /** `id` stays the same in every version of the contract and is nobody else's; `contract` is this version; `code` is short, for people, and may be another contractor's too. */
    private static final String[] PROJECT={"id","contract","version","code","number","work","client","site","contractor"};
    // What Measurement makes of a length, in metres.
    private static final java.util.regex.Pattern LENGTH=java.util.regex.Pattern.compile("-?\\d{1,9}(\\.\\d{1,60})?"), ID=java.util.regex.Pattern.compile("[A-Za-z0-9_-]{1,80}");

    static final class Item {
        final String key,name,unit,rate; final Shape shape;
        Item(String key,String name,String unit,String rate,Shape shape) { this.key=key; this.name=name; this.unit=unit; this.rate=rate; this.shape=shape; }
    }
    /** One measurement of an item: description, nos, length, breadth and height, lengths in metres. */
    static final class Row {
        final String key,id; String[] cells; Mark mark=new Mark();
        Row(String key,String id,String... cells) { this.key=key; this.id=id; this.cells=cells; }
    }
    /** A failure whose message is written for the user. */
    static final class Unusable extends IOException { Unusable(String message) { super(message); } }

    final Map<String,String> project=new LinkedHashMap<>();
    final List<Item> items=new ArrayList<>();
    /** Empty in a rate list. */
    String sheet="";
    /** The measurements that these are a correction copy of; empty in an original. */
    String of="";
    /** Seals left out on reading because they did not fit their figures. Not stored. */
    int broken;
    /** The name given to the measurements, and the project code typed at site. */
    String name="",code="";
    boolean imperial;
    /** When it was made, and when it was last sent; 0 for never. */
    long made,sent;
    final List<Row> rows=new ArrayList<>();

    boolean measured() { return !sheet.isEmpty(); }
    /** Measurements by items of work that the engineer made, with no rate list and no contract behind them. */
    boolean own() { return get("contract").startsWith("own-"); }
    static SiteFile own(String id,String sheet,String work,long now) {
        SiteFile file=new SiteFile(); for(String field:PROJECT) file.project.put(field,""); file.project.put("id","own-"+id); file.project.put("contract","own-"+id); file.project.put("code","OWN"); file.project.put("work",work); file.sheet=sheet; file.made=now; return file;
    }
    String get(String field) { return project.getOrDefault(field,""); }
    Item item(String key) { for(Item item:items) if(item.key.equals(key)) return item; return null; }
    List<Row> rows(String key) { List<Row> found=new ArrayList<>(); for(Row row:rows) if(row.key.equals(key)) found.add(row); return found; }
    boolean correction() { return !of.isEmpty(); }
    /** What a seal in this file is for. */
    String place(Row row) { return get("id")+"/"+row.id; }
    int sealed() { int count=0; for(Row row:rows) if(row.mark.seal!=null && !row.mark.gone()) count++; return count; }
    int changed() { int count=0; for(Row row:rows) if(!row.mark.change.isEmpty()) count++; return count; }
    /** The same measurements under a new number, to be corrected. The original stays as it is. */
    SiteFile correct(String id,long now) {
        SiteFile copy=new SiteFile(); copy.project.putAll(project); copy.items.addAll(items); copy.sheet=id; copy.of=sheet; copy.name=name; copy.code=code; copy.imperial=imperial; copy.made=now;
        for(Row row:rows) if(!row.mark.gone()) { Row same=new Row(row.key,row.id,row.cells.clone()); same.mark.seal=row.mark.seal; copy.rows.add(same); }
        return copy;
    }
    String work() { return get("work").isEmpty()?"Contract "+get("number"):get("work"); }

    /** Codes are typed by hand: case and spaces do not count. */
    static boolean same(String one,String other) { return plain(one).equals(plain(other)) && !plain(one).isEmpty(); }
    static String plain(String code) { return code.replaceAll("\\s+","").toUpperCase(java.util.Locale.ROOT); }

    String fileName() {
        String name=(get("code")+" "+work()+(measured()?correction()?" correction":" measurements"+(this.name.isEmpty()?"":" "+this.name):" rate list")).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+"," ").replaceAll("\\s+"," ").trim();
        return (name.length()>90?name.substring(0,90).trim():name)+".json";
    }

    String text() {
        try {
            JSONObject all=new JSONObject().put("site",VERSION).put("project",new JSONObject(project)).put("made",made); JSONArray list=new JSONArray(),taken=new JSONArray();
            for(Item one:items) {
                JSONObject item=new JSONObject().put("key",one.key).put("name",one.name).put("unit",one.unit).put("rate",one.rate);
                if(!one.shape.plain()) item.put("form",one.shape.form).put("fixed",new JSONArray(java.util.Arrays.asList(one.shape.fixed))); list.put(item);
            }
            all.put("items",list);
            if(measured()) {
                for(Row one:rows) { JSONObject row=new JSONObject().put("key",one.key).put("id",one.id).put("cells",new JSONArray(java.util.Arrays.asList(one.cells))); one.mark.write(row); taken.put(row); }
                all.put("sheet",sheet).put("of",of).put("name",name).put("code",code).put("imperial",imperial).put("sent",sent).put("rows",taken);
            }
            return all.toString();
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }

    static SiteFile read(String text) throws IOException {
        try {
            JSONObject all=new JSONObject(text); int version=all.optInt("site");
            if(version<1) throw new Unusable("This is not a rate list or a site measurement file.");
            if(version>VERSION) throw new Unusable("This file was made by a newer version. Update this app first.");
            SiteFile file=new SiteFile(); JSONObject project=all.getJSONObject("project");
            for(String field:PROJECT) file.project.put(field,words(project.optString(field),300));
            if(!ID.matcher(file.get("id")).matches() || !ID.matcher(file.get("contract")).matches() || file.get("code").isEmpty()) throw new Unusable("This file does not say which project it belongs to.");
            file.made=all.optLong("made");
            JSONArray list=all.getJSONArray("items"); Set<String> keys=new HashSet<>(),ids=new HashSet<>();
            if(list.length()==0 && !file.own() || list.length()>ITEMS) throw new IOException("Items");
            for(int i=0;i<list.length();i++) {
                JSONObject one=list.getJSONObject(i); Item item=new Item(id(one.getString("key")),words(one.getString("name"),300),words(one.getString("unit"),20),one.getString("rate"),shape(one));
                if(!keys.add(item.key) || !item.rate.matches("|\\d{1,10}(\\.\\d{1,2})?")) throw new IOException("Item");
                file.items.add(item);
            }
            file.sheet=all.optString("sheet"); if(!file.measured()) return file;
            id(file.sheet); file.of=all.optString("of"); if(file.correction()) id(file.of); int[] broken={0}; file.name=words(all.optString("name"),100); file.code=words(all.optString("code"),40); file.imperial=all.optBoolean("imperial"); file.sent=all.optLong("sent");
            JSONArray rows=all.getJSONArray("rows"); if(rows.length()>ROWS) throw new IOException("Rows");
            for(int i=0;i<rows.length();i++) {
                JSONObject one=rows.getJSONObject(i); JSONArray cells=one.getJSONArray("cells"); String[] values=new String[5];
                for(int c=0;c<5;c++) values[c]=c<2?words(cells.getString(c),c==0?300:40):cells.getString(c);
                Measurement.count(values[1]); for(int c=2;c<5;c++) if(!values[c].isEmpty() && !LENGTH.matcher(values[c]).matches()) throw new IOException("Length");
                Row row=new Row(one.getString("key"),id(one.getString("id")),values);
                if(!keys.contains(row.key) || !ids.add(row.id)) throw new IOException("Row");
                row.mark=Mark.read(one,row.key,row.cells,broken); if(!file.correction() && !row.mark.change.isEmpty()) throw new IOException("Change");
                if(row.mark.seal!=null && !row.mark.seal.of.equals(file.place(row))) { row.mark.seal=null; broken[0]++; }
                if(row.mark.wasSeal!=null && !row.mark.wasSeal.of.equals(file.place(row))) { row.mark.wasSeal=null; broken[0]++; }
                file.rows.add(row);
            }
            file.broken=broken[0];
            return file;
        } catch(Unusable known) { throw known; }
        catch(JSONException | IOException | IllegalArgumentException | ArithmeticException | StackOverflowError error) { throw new Unusable("This file is damaged or is not a rate list or site measurement file."); }
    }
    /** How an item is measured, as stored with it. */
    static Shape shape(JSONObject item) throws JSONException {
        Shape shape=new Shape(); String form=item.optString("form"); for(String[] one:Shape.FORMS) if(one[0].equals(form)) shape.form=form;
        JSONArray fixed=item.optJSONArray("fixed");
        if(fixed!=null) for(int i=0;i<3;i++) { String size=fixed.getString(i); if(!size.isEmpty() && (!LENGTH.matcher(size).matches() || new java.math.BigDecimal(size).signum()<=0)) throw new JSONException("Fixed"); shape.fixed[i]=size; }
        return shape;
    }
    private static String id(String text) throws IOException { if(!ID.matcher(text).matches()) throw new IOException("Id"); return text; }
    private static String words(String text,int most) throws IOException { if(text.length()>most) throw new IOException("Too long"); return text.replaceAll("\\p{Cntrl}+"," "); }
}

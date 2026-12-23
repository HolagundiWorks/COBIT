package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;

/**
 * Bills and item lists on the phone, for its own screens and the PC's page alike. Every change reads the stored
 * document, alters it and writes it back in one step, so the two never overwrite each other's work.
 */
final class CobitStore {
    private static CobitStore one;
    static synchronized CobitStore of(Context context) { if(one==null) one=new CobitStore(context.getApplicationContext()); return one; }

    // Each document has an entry of its own: one that is damaged is passed over, kept, and hides no other.
    private static final String BOOK="book-", LIST="list-", PROFILE="profile", LOGO="logo", TERMS="terms";
    private final SharedPreferences data;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Set<Runnable> watchers=new CopyOnWriteArraySet<>();
    private long change=System.currentTimeMillis();

    private CobitStore(Context context) { data=context.getSharedPreferences("cobit",Context.MODE_PRIVATE); }

    /** Runs on the main thread after every change, wherever it was made. */
    void watch(Runnable watcher) { watchers.add(watcher); }
    void leave(Runnable watcher) { watchers.remove(watcher); }
    synchronized long change() { return change; }

    static String id() { return UUID.randomUUID().toString(); }

    synchronized List<Cobit.Book> books() {
        List<Cobit.Book> books=new ArrayList<>();
        for(String key:data.getAll().keySet()) if(key.startsWith(BOOK)) { Cobit.Book book=book(key.substring(BOOK.length())); if(book!=null) books.add(book); }
        books.sort((a,b)->Long.compare(b.created,a.created));
        return books;
    }

    /** Newest list first, its versions together with the highest on top. */
    synchronized List<Cobit.ItemList> lists() {
        List<Cobit.ItemList> lists=new ArrayList<>();
        java.util.Map<String,Long> newest=new java.util.HashMap<>();
        for(String key:data.getAll().keySet()) if(key.startsWith(LIST)) {
            Cobit.ItemList list=list(key.substring(LIST.length()));
            if(list!=null) { lists.add(list); newest.merge(list.family,list.created,Math::max); }
        }
        lists.sort((a,b)->a.family.equals(b.family)?b.version-a.version
            :newest.get(a.family).equals(newest.get(b.family))?a.family.compareTo(b.family):Long.compare(newest.get(b.family),newest.get(a.family)));
        return lists;
    }

    /** Null if there is none, or it cannot be read. */
    synchronized Cobit.Book book(String id) { return book(id,data.getString(BOOK+id,null)); }
    private static Cobit.Book book(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text);
            Cobit.Book book=new Cobit.Book(id,from.getLong("created"));
            book.work=from.getString("work"); book.client=from.getString("client"); book.number=from.getString("number");
            book.contractor=from.getString("contractor"); book.date=from.getString("date"); book.imperial=from.getBoolean("imperial");
            book.rates=from.getString("rates"); book.list=from.getString("list"); book.kind=Cobit.kind(from.optString("kind"))[0];
            book.status=Cobit.status(from.optString("status"))[0]; book.from=from.optString("from"); book.discount=Cobit.percent(from.optString("discount"));
            JSONArray entries=from.getJSONArray("entries");
            for(int i=0;i<entries.length();i++) {
                JSONObject one=entries.getJSONObject(i);
                Cobit.Entry entry=new Cobit.Entry(item(one.getJSONObject("item")));
                JSONArray rows=one.getJSONArray("rows");
                for(int r=0;r<rows.length();r++) {
                    JSONObject row=rows.getJSONObject(r); JSONArray cells=row.getJSONArray("cells");
                    String[] values=new String[5];
                    for(int c=0;c<5;c++) values[c]=cells.getString(c);
                    // Throws if a figure is not one.
                    Measurement.count(values[1]); for(int c=2;c<5;c++) if(!values[c].isEmpty()) new BigDecimal(values[c]);
                    entry.rows.add(new Cobit.Row(row.getString("id"),values));
                }
                book.entries.add(entry);
            }
            return book;
        } catch(JSONException | IllegalArgumentException | ArithmeticException error) { Log.w("Cobit","Could not read a bill",error); return null; }
    }

    synchronized Cobit.ItemList list(String id) { return list(id,data.getString(LIST+id,null)); }
    private static Cobit.ItemList list(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text);
            Cobit.ItemList list=new Cobit.ItemList(id,from.getString("family"),from.getInt("version"),from.getLong("created"));
            list.name=from.getString("name"); list.client=from.optString("client"); list.work=from.optString("work"); list.number=from.optString("number");
            JSONArray items=from.getJSONArray("items");
            for(int i=0;i<items.length();i++) list.items.add(item(items.getJSONObject(i)));
            return list;
        } catch(JSONException | IllegalArgumentException error) { Log.w("Cobit","Could not read an item list",error); return null; }
    }

    /** A new bill or estimate, with the units and the item list of the latest one. Each of the two is numbered by itself, from 1 in every financial year. */
    synchronized Cobit.Book addBook(boolean estimate) {
        Cobit.Book book=fresh(estimate); write(book);
        return book;
    }
    /** Makes a bill from an estimate. Null if the estimate is gone. */
    synchronized Cobit.Book convert(String id,String kind,boolean measures) {
        Cobit.Book from=book(id);
        if(from==null || !Cobit.estimate(from)) return null;
        Cobit.Book bill=fresh(false); Cobit.convert(from,bill,measures,CobitStore::id);
        if(!kind.equals(Cobit.ESTIMATE)) bill.kind=Cobit.kind(kind)[0];
        write(bill);
        return bill;
    }
    private Cobit.Book fresh(boolean estimate) {
        Cobit.Book book=new Cobit.Book(id(),System.currentTimeMillis()); if(estimate) book.kind=Cobit.ESTIMATE;
        List<Cobit.Book> before=books(); List<Cobit.ItemList> lists=lists();
        book.imperial=before.isEmpty() || before.get(0).imperial;
        book.date=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).toString(); int number=0;
        for(Cobit.Book other:before) if(Cobit.estimate(other)==estimate && Cobit.year(other.date).equals(Cobit.year(book.date)) && other.number.matches("\\d{1,8}")) number=Math.max(number,Integer.parseInt(other.number));
        book.number=String.valueOf(number+1);
        Cobit.ItemList list=before.isEmpty()?null:list(before.get(0).list);
        if(list==null && !lists.isEmpty()) list=lists.get(0);
        if(list!=null) Cobit.apply(book,list);
        return book;
    }

    synchronized Cobit.ItemList addList() {
        String id=id();
        Cobit.ItemList list=new Cobit.ItemList(id,id,1,System.currentTimeMillis());
        write(list);
        return list;
    }

    /** Null if the list is gone. */
    synchronized Cobit.ItemList duplicate(String id) {
        Cobit.ItemList list=list(id);
        if(list==null) return null;
        Cobit.ItemList next=Cobit.duplicate(list,lists(),id(),System.currentTimeMillis());
        write(next);
        return next;
    }

    /** False if the bill is gone. Nothing is written when the change throws, which it does for a finalised bill. */
    synchronized boolean editBook(String id,Consumer<Cobit.Book> change) {
        Cobit.Book book=book(id);
        if(book==null) return false;
        if(Cobit.locked(book)) throw new Cobit.Finalised();
        change.accept(book); write(book);
        return true;
    }
    synchronized boolean setStatus(String id,String status) {
        Cobit.Book book=book(id);
        if(book==null) return false;
        book.status=Cobit.status(status)[0]; write(book);
        return true;
    }
    synchronized boolean editList(String id,Consumer<Cobit.ItemList> change) {
        Cobit.ItemList list=list(id);
        if(list==null) return false;
        change.accept(list); write(list);
        return true;
    }

    /** Every field of Cobit.PROFILE, empty if not filled in. Until there is a profile, the name on the latest bill serves. */
    synchronized java.util.Map<String,String> profile() {
        java.util.Map<String,String> profile=new java.util.LinkedHashMap<>();
        String text=data.getString(PROFILE,null);
        JSONObject from=new JSONObject();
        if(text!=null) try { from=new JSONObject(text); } catch(JSONException error) { Log.w("Cobit","Could not read the profile",error); }
        for(String[] field:Cobit.PROFILE) profile.put(field[0],from.optString(field[0]));
        if(text==null) for(Cobit.Book book:books()) if(!book.contractor.isEmpty()) { profile.put("name",book.contractor); break; }
        return profile;
    }
    synchronized void editProfile(Consumer<java.util.Map<String,String>> change) {
        java.util.Map<String,String> profile=profile();
        change.accept(profile); put(PROFILE,new JSONObject(profile));
    }

    /** The contractor's logo as a PNG or JPEG file, or null. */
    synchronized byte[] logo() {
        String text=data.getString(LOGO,null);
        try { return text==null?null:Base64.decode(text,Base64.NO_WRAP); } catch(IllegalArgumentException error) { Log.w("Cobit","Could not read the logo",error); return null; }
    }
    /** Changes with every other logo; empty without one. */
    synchronized String logoVersion() { String text=data.getString(LOGO,null); return text==null?"":Integer.toHexString(text.hashCode()); }
    synchronized void setLogo(byte[] file) {
        SharedPreferences.Editor edit=data.edit();
        if(file==null) edit.remove(LOGO); else edit.putString(LOGO,Base64.encodeToString(file,Base64.NO_WRAP));
        if(!edit.commit()) throw new IllegalStateException("The phone could not store this");
        changed();
    }

    /** The terms and conditions of a quotation, one after another. */
    synchronized List<String> terms() {
        List<String> terms=new ArrayList<>(); String text=data.getString(TERMS,null);
        if(text!=null) try { JSONArray from=new JSONArray(text); for(int i=0;i<from.length();i++) terms.add(from.getString(i)); return terms; }
        catch(JSONException error) { Log.w("Cobit","Could not read the terms",error); terms.clear(); }
        terms.addAll(java.util.Arrays.asList(Cobit.TERMS));
        return terms;
    }
    /** Empty ones are left out. */
    synchronized void setTerms(List<String> terms) {
        JSONArray kept=new JSONArray(); for(String term:terms) if(!term.trim().isEmpty()) kept.put(term.trim());
        if(!data.edit().putString(TERMS,kept.toString()).commit()) throw new IllegalStateException("The phone could not store this");
        changed();
    }

    synchronized void deleteBook(String id) { data.edit().remove(BOOK+id).commit(); changed(); }
    synchronized void deleteList(String id) { data.edit().remove(LIST+id).commit(); changed(); }

    /** Everything as it is stored, for a backup. A damaged document goes along as it is. */
    synchronized JSONObject documents() throws JSONException {
        JSONObject all=new JSONObject();
        for(java.util.Map.Entry<String,?> entry:data.getAll().entrySet()) if(document(entry.getKey())) all.put(entry.getKey(),entry.getValue());
        return all;
    }

    /** Puts these in place of every bill, list and the profile. Changes nothing if any of them is not a document. */
    synchronized boolean replace(JSONObject documents) throws JSONException {
        SharedPreferences.Editor edit=data.edit();
        // A backup without a profile, a logo or terms leaves the ones here alone.
        for(String key:data.getAll().keySet()) if(document(key) && (key.startsWith(BOOK) || key.startsWith(LIST) || documents.has(key))) edit.remove(key);
        for(java.util.Iterator<String> keys=documents.keys();keys.hasNext();) {
            String key=keys.next(); Object text=documents.get(key);
            if(!document(key) || !(text instanceof String)) return false;
            edit.putString(key,(String)text);
        }
        boolean done=edit.commit();
        changed();
        return done;
    }
    /** What a stored document is: bill, estimate, list or company, damaged, or empty if it is none of COBIT's. */
    static String what(String key,String text) {
        if(!document(key)) return "";
        if(key.startsWith(BOOK)) { Cobit.Book book=book(key.substring(BOOK.length()),text); return book==null?"damaged":Cobit.estimate(book)?"estimate":"bill"; }
        if(key.startsWith(LIST)) return list(key.substring(LIST.length()),text)==null?"damaged":"list";
        return "company";
    }
    private static boolean document(String key) { return key.startsWith(BOOK) || key.startsWith(LIST) || key.equals(PROFILE) || key.equals(LOGO) || key.equals(TERMS); }

    private void changed() { change++; for(Runnable watcher:watchers) main.post(watcher); }

    private void write(Cobit.Book book) {
        try {
            JSONArray entries=new JSONArray();
            for(Cobit.Entry entry:book.entries) {
                JSONArray rows=new JSONArray();
                for(Cobit.Row row:entry.rows) rows.put(new JSONObject().put("id",row.id).put("cells",new JSONArray(java.util.Arrays.asList(row.cells))));
                entries.put(new JSONObject().put("item",json(entry.item)).put("rows",rows));
            }
            put(BOOK+book.id,new JSONObject().put("created",book.created).put("work",book.work).put("client",book.client).put("number",book.number)
                .put("contractor",book.contractor).put("date",book.date).put("imperial",book.imperial).put("rates",book.rates).put("list",book.list).put("kind",book.kind).put("status",book.status).put("from",book.from).put("discount",Cobit.percent(book)).put("entries",entries));
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    private void write(Cobit.ItemList list) {
        try {
            JSONArray items=new JSONArray();
            for(Cobit.Item item:list.items) items.put(json(item));
            put(LIST+list.id,new JSONObject().put("created",list.created).put("family",list.family).put("version",list.version).put("name",list.name).put("client",list.client).put("work",list.work).put("number",list.number).put("items",items));
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    private void put(String key,JSONObject document) {
        if(!data.edit().putString(key,document.toString()).commit()) throw new IllegalStateException("The phone could not store this");
        changed();
    }

    private static JSONObject json(Cobit.Item item) throws JSONException {
        return new JSONObject().put("key",item.key).put("name",item.name).put("unit",item.unit).put("rate",item.rate==null?"":item.rate.toPlainString());
    }
    private static Cobit.Item item(JSONObject from) throws JSONException {
        Cobit.Item item=new Cobit.Item(from.getString("key"));
        item.name=from.getString("name"); item.unit=from.getString("unit"); item.rate=Cobit.rate(from.getString("rate"));
        return item;
    }
}

package local.dashboard;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What a bill is made of and how it adds up. Amounts never include GST or any other tax. */
final class Cobit {
    private static final MathContext MATH=MathContext.DECIMAL128;

    /** A unit of measure: how many dimensions it takes, its size in metres, and the decimals it is billed to. */
    static final class Unit {
        final String name; final int dimensions,decimals; final BigDecimal size;
        private Unit(String name,int dimensions,String size,int decimals) { this.name=name; this.dimensions=dimensions; this.size=new BigDecimal(size); this.decimals=decimals; }
    }
    static final Map<String,Unit> UNITS=new LinkedHashMap<>();
    static {
        for(Unit unit:new Unit[]{
            new Unit("Nos",0,"1",2), new Unit("Rft",1,"0.3048",2), new Unit("sq ft",2,"0.09290304",2), new Unit("cu ft",3,"0.028316846592",2),
            new Unit("brass",3,"2.8316846592",3), new Unit("Rm",1,"1",2), new Unit("sq m",2,"1",2), new Unit("cu m",3,"1",3),
            new Unit("kg",0,"1",2), new Unit("MT",0,"1",3), new Unit("bag",0,"1",2), new Unit("set",0,"1",2), new Unit("day",0,"1",2), new Unit("LS",0,"1",2)
        }) UNITS.put(unit.name,unit);
    }

    /** A kind of work with its rate. The key stays the same in every version of a list, which is how rates find their items. */
    static final class Item {
        String key,name="",unit="Nos"; /** Null until one is set. */ BigDecimal rate;
        Item(String key) { this.key=key; }
        Item copy() { Item item=new Item(key); item.name=name; item.unit=unit; item.rate=rate; return item; }
    }

    /** Items with rates. Versions of one list share a family. */
    static final class ItemList {
        final String id,family; final int version; final long created; String name="";
        /** Whom the last quotation made from it was for, for what work and under which number. */ String client="",work="",number="";
        final List<Item> items=new ArrayList<>();
        ItemList(String id,String family,int version,long created) { this.id=id; this.family=family; this.version=version; this.created=created; }
        String title() { return (name.isEmpty()?"Item list":name)+" v"+version; }
        Item item(String key) { for(Item item:items) if(item.key.equals(key)) return item; return null; }
    }

    /** One measurement: description, nos, length, breadth and height, as in ARLU's site measurements. Lengths are in metres. */
    static final class Row {
        final String id; String[] cells;
        Row(String id,String... cells) { this.id=id; this.cells=cells; }
    }

    /** An item in a bill, with a copy of its rate, so that later changes to the list leave the bill alone. */
    static final class Entry {
        Item item; final List<Row> rows=new ArrayList<>();
        Entry(Item item) { this.item=item; }
        Row row(String id) { for(Row row:rows) if(row.id.equals(id)) return row; return null; }
    }

    /** What the contractor may fill in about themself, in the order it is asked for: the stored name and the one shown. */
    static final String[][] PROFILE={{"name","Business name"},{"person","Contact person"},{"registration","GSTIN or registration no."},{"phone","Phone"},{"email","Email"},{"address","Address"}};

    /** The lines printed under the business name; those left empty are skipped. */
    static List<String> letterhead(java.util.Map<String,String> profile) {
        List<String> lines=new ArrayList<>();
        String address=profile.getOrDefault("address",""),registration=profile.getOrDefault("registration","");
        if(!address.isEmpty()) lines.add(address);
        List<String> reach=new ArrayList<>();
        for(String name:new String[]{"phone","email"}) if(!profile.getOrDefault(name,"").isEmpty()) reach.add(profile.get(name));
        if(!reach.isEmpty()) lines.add(String.join("   ·   ",reach));
        if(!registration.isEmpty()) lines.add("GSTIN / Reg. no. "+registration);
        return lines;
    }

    /** What stands under a quotation until the contractor writes their own. */
    static final String[] TERMS={"This quotation is valid for 30 days from its date.",
        "Payment is for the work measured at site, against running account bills.","Work not listed above is charged extra, at a rate agreed before it starts."};

    /** The financial year of a date, April to March, as 2026–27; empty if it is not a date. */
    static String year(String date) {
        try { java.time.LocalDate day=java.time.LocalDate.parse(date); int first=day.getMonthValue()>=4?day.getYear():day.getYear()-1; return first+"–"+String.format(java.util.Locale.ROOT,"%02d",(first+1)%100); }
        catch(java.time.DateTimeException none) { return ""; }
    }
    /** The years these bills or estimates are of, the latest first. */
    static List<String> years(List<Book> books) {
        java.util.TreeSet<String> years=new java.util.TreeSet<>(java.util.Collections.reverseOrder());
        for(Book book:books) if(!year(book.date).isEmpty()) years.add(year(book.date));
        return new ArrayList<>(years);
    }

    /** How far a bill or an estimate has come. A finalised one cannot be edited until its status is changed again. */
    static final String[][] STATUSES={{"draft","Draft"},{"processing","Under processing"},{"final","Finalised"}};
    static String[] status(String name) { for(String[] status:STATUSES) if(status[0].equals(name)) return status; return STATUSES[0]; }
    static boolean locked(Book book) { return book.status.equals("final"); }
    static final class Finalised extends IllegalArgumentException { Finalised() { super("It is finalised. Change its status to edit it."); } }

    /** The kind of a book that is an estimate and not a bill. */
    static final String ESTIMATE="estimate";
    static boolean estimate(Book book) { return book.kind.equals(ESTIMATE); }
    static String open(Book book) { return estimate(book)?"not priced":"not billed"; }
    /** Puts the work of an estimate into this new bill, with or without its measurements. The estimate stays as it is. */
    static void convert(Book from,Book bill,boolean measures,java.util.function.Supplier<String> ids) {
        bill.work=from.work; bill.client=from.client; bill.clientId=from.clientId; bill.contractor=from.contractor; bill.imperial=from.imperial; bill.rates=from.rates; bill.list=from.list; bill.discount=from.discount; bill.from=label(from);
        bill.entries.clear();
        for(Entry entry:from.entries) {
            Entry copy=new Entry(entry.item.copy()); bill.entries.add(copy);
            if(measures) for(Row row:entry.rows) copy.rows.add(new Row(ids.get(),row.cells.clone()));
        }
    }

    /** What a contractor's bill can be: the stored name, the title printed on it and the short one. */
    static final String[][] KINDS={{"running","Running Account Bill","RA Bill"},{"final","Final Bill","Final Bill"},{"only","First and Final Bill","First and Final Bill"},{ESTIMATE,"Estimate","Estimate"}};
    static String[] kind(String name) { for(String[] kind:KINDS) if(kind[0].equals(name)) return kind; return KINDS[0]; }
    static String label(Book book) { return (kind(book.kind)[2]+" "+book.number).trim(); }

    static final class Book {
        final String id; final long created;
        String work="",client="",number="",contractor="",date="",rates="",list="",kind="running",status="draft",/** The estimate it was made from. */ from="",/** The client in the client list, if they are in it. */ clientId="",/** What was printed as the client when this was finalised. Later changes to the client leave it alone. */ billed=""; boolean imperial; /** Percent taken off the total; null for none. */ BigDecimal discount;
        final List<Entry> entries=new ArrayList<>();
        Book(String id,long created) { this.id=id; this.created=created; }
        Entry entry(String key) { for(Entry entry:entries) if(entry.item.key.equals(key)) return entry; return null; }
    }

    /** What an item comes to. The amount is null while a rate is missing or a measurement does not suit the unit. */
    static final class Sum { BigDecimal quantity=BigDecimal.ZERO,amount; int wrong; }
    static final class Total { /** Before the discount, the discount, and what is left to pay. */ BigDecimal gross=BigDecimal.ZERO,less=BigDecimal.ZERO,amount; /** Items that could not be billed. */ int open; }

    private Cobit() { }

    static Unit unit(String name) { Unit unit=UNITS.get(name); return unit==null?UNITS.get("Nos"):unit; }

    private static BigDecimal metres(String stored) { return stored.isEmpty()?null:new BigDecimal(stored); }

    /**
     * The quantity of one row in this unit, rounded as it is printed, so that a bill can be checked by hand.
     * Null when the row holds no figures; throws when its dimensions are not those of the unit.
     */
    static BigDecimal quantity(String[] cells,Unit unit) {
        BigDecimal nos=Measurement.count(cells[1]),product=nos==null?BigDecimal.ONE:nos;
        int dimensions=0;
        for(int i=2;i<5;i++) {
            BigDecimal side=metres(cells[i]);
            if(side==null) continue;
            product=product.multiply(side,MATH); dimensions++;
        }
        if(dimensions==0 && nos==null) return null;
        if(dimensions!=unit.dimensions) throw new IllegalArgumentException(needs(unit));
        return product.divide(unit.size,MATH).setScale(unit.decimals,RoundingMode.HALF_UP);
    }

    static String needs(Unit unit) {
        return unit.name+" needs "+(unit.dimensions==0?"only Nos":unit.dimensions==1?"one length":unit.dimensions==2?"two lengths":"three lengths");
    }

    static Sum sum(Entry entry) {
        Sum sum=new Sum(); Unit unit=unit(entry.item.unit);
        for(Row row:entry.rows) try {
            BigDecimal quantity=quantity(row.cells,unit);
            if(quantity!=null) sum.quantity=sum.quantity.add(quantity);
        } catch(IllegalArgumentException | ArithmeticException error) { sum.wrong++; }
        if(sum.wrong==0 && entry.item.rate!=null) sum.amount=sum.quantity.multiply(entry.item.rate).setScale(2,RoundingMode.HALF_UP);
        return sum;
    }

    static Total total(Book book) {
        Total total=new Total();
        for(Entry entry:book.entries) {
            Sum sum=sum(entry);
            if(sum.amount==null) total.open++; else total.gross=total.gross.add(sum.amount);
        }
        return less(total,book.discount);
    }
    /** Takes the discount off, if there is one. */
    static Total less(Total total,BigDecimal discount) {
        if(discount!=null) total.less=total.gross.multiply(discount).divide(new BigDecimal(100),2,RoundingMode.HALF_UP);
        total.amount=total.gross.subtract(total.less);
        return total;
    }

    /** Gives the bill the names, units and rates of this list. Returns how many of its items the list has no rate for; they stay as they were. */
    static int apply(Book book,ItemList list) {
        int missing=0;
        for(Entry entry:book.entries) {
            Item item=list.item(entry.item.key);
            if(item==null || item.rate==null && entry.item.rate!=null) missing++; else entry.item=item.copy();
        }
        book.list=list.id; book.rates=list.title();
        return missing;
    }

    /** The next version of this list: the same items under a new number. */
    static ItemList duplicate(ItemList list,List<ItemList> all,String id,long now) {
        int last=list.version;
        for(ItemList other:all) if(other.family.equals(list.family)) last=Math.max(last,other.version);
        ItemList next=new ItemList(id,list.family,last+1,now);
        next.name=list.name;
        for(Item item:list.items) next.items.add(item.copy());
        return next;
    }

    /** A typed rate; null when blank. */
    static BigDecimal rate(String typed) {
        String text=typed.replaceAll("[,₹\\s]","");
        if(text.isEmpty()) return null;
        if(!text.matches("\\d{1,10}(\\.\\d{0,2})?|\\.\\d{1,2}")) throw new IllegalArgumentException("A rate is a number with up to two decimals");
        return new BigDecimal(text.endsWith(".")?text.substring(0,text.length()-1):text).setScale(2);
    }

    /** A typed discount in percent; null when it is blank or nothing. */
    static BigDecimal percent(String typed) {
        String text=typed.replaceAll("[%\\s]",""); if(text.isEmpty()) return null;
        if(!text.matches("\\d{1,3}(\\.\\d{0,2})?|\\.\\d{1,2}")) throw new IllegalArgumentException("A discount is a percentage from 0 to 100");
        BigDecimal value=new BigDecimal(text.endsWith(".")?text.substring(0,text.length()-1):text);
        if(value.compareTo(new BigDecimal(100))>0) throw new IllegalArgumentException("A discount is a percentage from 0 to 100");
        return value.signum()==0?null:value;
    }
    static String percent(Book book) { return percent(book.discount); }
    static String percent(BigDecimal discount) { return discount==null?"":discount.stripTrailingZeros().toPlainString(); }

    /** Rupees with Indian separators: 12,34,567.00 */
    static String money(BigDecimal value) {
        String text=value.abs().setScale(2,RoundingMode.HALF_UP).toPlainString();
        return (value.signum()<0?"−":"")+group(text.substring(0,text.length()-3))+text.substring(text.length()-3);
    }
    private static String group(String whole) {
        if(whole.length()<=3) return whole;
        String last=whole.substring(whole.length()-3),rest=whole.substring(0,whole.length()-3);
        return rest.replaceAll("(\\d)(?=(\\d\\d)+$)","$1,")+","+last;
    }

    /** A quantity to the unit's decimals; a plain count loses its zeros. */
    static String figure(BigDecimal quantity,Unit unit) {
        String text=quantity.abs().setScale(unit.decimals,RoundingMode.HALF_UP).toPlainString();
        int point=text.indexOf('.');
        String fraction=text.substring(point);
        if(unit.dimensions==0 && !unit.name.equals("MT")) fraction=fraction.replaceAll("\\.?0+$","");
        return (quantity.signum()<0?"−":"")+group(text.substring(0,point))+fraction;
    }

    /** What was typed for a measurement on the PC, read as the phone reads it. An untouched length keeps its exact value. */
    static String[] typed(String[] before,boolean imperial,String[] typed) {
        String[] cells=before==null?new String[]{"","","","",""}:before.clone();
        cells[0]=typed[0].trim();
        for(int i=1;i<5;i++) {
            String text=plain(typed[i]);
            if(text.length()>40) throw new IllegalArgumentException("Too long");
            if(i==1) { Measurement.count(text); cells[1]=text; continue; }
            if(text.equals(plain(length(cells[i],imperial)))) continue;
            BigDecimal value=Measurement.length(text,imperial);
            cells[i]=value==null?"":value.toPlainString();
        }
        return cells;
    }
    /** A PC keyboard has other signs than ours. Between feet and inches a hyphen only joins. */
    private static String plain(String text) {
        return text.trim().replaceAll("[xX*]","×").replaceAll("^-|(?<!')\\s*-\\s*|(?<=')\\s+-\\s+","−");
    }
    static String length(String stored,boolean imperial) { return Measurement.format(metres(stored),imperial); }
}

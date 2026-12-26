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
        /** Weighed by length and bar dia, which counts twice. */ final boolean steel;
        /** What each length is rounded up to for billing, in metres; null for as measured. */ final BigDecimal round; private final Shape shape;
        private Unit(String name,int dimensions,String size,int decimals) { this.name=name; this.dimensions=dimensions; this.size=new BigDecimal(size); this.decimals=decimals; steel=false; round=null; shape=null; }
        private Unit(Unit of,Item item) {
            name=of.name; shape=item.shape; steel=shape.steel(name,item.name); dimensions=steel?2:of.dimensions; size=steel?new BigDecimal(name.equals("MT")?"0.162":"0.000162"):of.size;
            // Until 2.0 these three were billed to three decimals, and what was finalised then stays so.
            decimals=item.exact && (name.equals("cu m") || name.equals("MT") || name.equals("brass"))?3:of.decimals;
            round=item.round>0 && !item.metric && !steel?new BigDecimal(item.round).multiply(new BigDecimal("0.0254")):null;
        }
        /** A length as it is billed. One that is fixed, or under a foot, is a thickness and stays. */
        BigDecimal billed(int side,BigDecimal length) {
            if(round==null || !shape.fixed[side].isEmpty() || length.abs().compareTo(new BigDecimal("0.3047"))<0) return length;
            return length.divide(round,9,RoundingMode.HALF_UP).setScale(0,RoundingMode.UP).multiply(round);
        }
    }
    /** What lengths can be rounded up to for billing, in inches. */
    static final int[] ROUNDS={0,3,6,9,12};
    static final Map<String,Unit> UNITS=new LinkedHashMap<>();
    static {
        for(Unit unit:new Unit[]{
            new Unit("Nos",0,"1",2), new Unit("Rft",1,"0.3048",2), new Unit("sq ft",2,"0.09290304",2), new Unit("cu ft",3,"0.028316846592",2),
            new Unit("brass",3,"2.8316846592",2), new Unit("Rm",1,"1",2), new Unit("sq m",2,"1",2), new Unit("cu m",3,"1",2),
            new Unit("kg",0,"1",2), new Unit("MT",0,"1",2), new Unit("bag",0,"1",2), new Unit("set",0,"1",2), new Unit("day",0,"1",2), new Unit("LS",0,"1",2)
        }) UNITS.put(unit.name,unit);
    }

    /** A kind of work with its rate. The key stays the same in every version of a list, which is how rates find their items. */
    static final class Item {
        String key,name="",unit="Nos"; /** Null until one is set. */ BigDecimal rate; Shape shape=new Shape();
        /** Only in a bill: what lengths are rounded up to, in inches; 0 for as measured. */ int round;
        /** Of the bill it is in, set as that is read: finalised with three decimals, and in metres. */ boolean exact,metric;
        Item(String key) { this.key=key; }
        Item copy() { Item item=new Item(key); item.name=name; item.unit=unit; item.rate=rate; item.shape=shape.copy(); item.round=round; return item; }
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
        final String id; String[] cells; Mark mark=new Mark();
        Row(String id,String... cells) { this.id=id; this.cells=cells; }
    }

    /** An item in a bill, with a copy of its rate, so that later changes to the list leave the bill alone. */
    static final class Entry {
        Item item; final List<Row> rows=new ArrayList<>();
        /** What earlier bills of this work have billed of it, in the unit of the item; null for nothing. */ BigDecimal before; /** It was billed in a unit that does not turn into this one, so that nothing can be subtracted. */ boolean clash;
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
    /** Puts a measurement in, or changes the one of this id. The figures of one taken on site stay, unless its seal is given up or this is a correction copy. */
    static void measure(Book book,Entry entry,String id,String[] cells,Seal fresh,boolean unseal) {
        Row old=entry.row(id);
        if(old==null) { Row row=new Row(id,cells); row.mark.seal=fresh; if(correction(book)) row.mark.change=Mark.ADDED; entry.rows.add(row); return; }
        if(old.mark.gone()) throw new Sealed("It is taken out of this correction copy. Put it back first.");
        if(!correction(book) && old.mark.seal!=null && !unseal && !Mark.sizes(old.cells,cells)) throw new Sealed("It was taken on site, so its figures stay. Make a correction copy, or edit it without its GPS tag.");
        old.mark.edit(old.cells,cells,correction(book),fresh); old.cells=cells;
    }
    static void unseal(Entry entry,String id) { Row row=entry.row(id); if(row!=null) row.mark.seal=null; }
    /** Deletes a measurement; in a correction copy one of the original stays on show, crossed out. */
    static void unmeasure(Book book,Entry entry,String id) {
        Row row=entry.row(id); if(row==null) return;
        if(correction(book)) { if(row.mark.remove()) entry.rows.remove(row); else { if(row.mark.was!=null) { row.cells=row.mark.was; row.mark.seal=row.mark.wasSeal; row.mark.back(); } row.mark.change=Mark.GONE; } return; }
        if(row.mark.seal!=null) throw new Sealed("It was taken on site and cannot be deleted. Make a correction copy, or take its GPS tag off first.");
        entry.rows.remove(row);
    }
    static void remove(Book book,String key) {
        Entry entry=book.entry(key); if(entry==null) return;
        if(correction(book)) { for(Row row:new ArrayList<>(entry.rows)) unmeasure(book,entry,row.id); if(!entry.rows.isEmpty()) return; }
        for(Row row:entry.rows) if(row.mark.seal!=null) throw new Sealed("It has measurements taken on site, which cannot be deleted. Make a correction copy, or take their GPS tags off first.");
        book.entries.remove(entry);
    }
    static final class Sealed extends IllegalArgumentException { Sealed(String message) { super(message); } }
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
            if(measures) for(Row row:entry.rows) if(!row.mark.gone()) { Row same=new Row(ids.get(),row.cells.clone()); same.mark.seal=row.mark.seal; copy.rows.add(same); }
        }
    }

    /** Makes this new book the correction copy of another: the same work and measurements, with every change to them marked. The original stays as it is. */
    static void correct(Book from,Book copy,int count) {
        convert(from,copy,false,null); copy.kind=from.kind; copy.from=from.from; copy.date=from.date; copy.sheet=""; copy.of=label(from); copy.number=from.number+"-C"+count; copy.net=from.net; copy.entries.clear();
        for(Entry entry:from.entries) { Entry same=new Entry(entry.item.copy()); copy.entries.add(same); for(Row row:entry.rows) if(!row.mark.gone()) { Row one=new Row(row.id,row.cells.clone()); one.mark.seal=row.mark.seal; same.rows.add(one); } }
    }
    static boolean correction(Book book) { return !book.of.isEmpty(); }
    static int changed(Book book) { int count=0; for(Entry entry:book.entries) for(Row row:entry.rows) if(!row.mark.change.isEmpty()) count++; return count; }
    static int sealed(Book book) { int count=0; for(Entry entry:book.entries) for(Row row:entry.rows) if(row.mark.seal!=null && !row.mark.gone()) count++; return count; }
    /** Tells the items how this bill is reckoned. Run whenever it is read. */
    static Book settle(Book book) { for(Entry entry:book.entries) { entry.item.exact=book.exact; entry.item.metric=!book.imperial; if(estimate(book)) entry.item.round=0; } return book; }
    static boolean rounded(Book book) { for(Entry entry:book.entries) if(unit(entry.item).round!=null) return true; return false; }

    /** What a contractor's bill can be: the stored name, the title printed on it and the short one. */
    static final String[][] KINDS={{"running","Running Account Bill","RA Bill"},{"final","Final Bill","Final Bill"},{"only","First and Final Bill","First and Final Bill"},{ESTIMATE,"Estimate","Estimate"}};
    static String[] kind(String name) { for(String[] kind:KINDS) if(kind[0].equals(name)) return kind; return KINDS[0]; }
    static String label(Book book) { return (kind(book.kind)[2]+" "+book.number).trim(); }

    static final class Book {
        final String id; final long created;
        String work="",client="",number="",contractor="",date="",rates="",list="",kind="running",status="draft",/** The measurements from the site it was made from. */ sheet="",/** The bill this is a correction copy of; empty in an original. */ of="",/** The estimate it was made from. */ from="",/** The client in the client list, if they are in it. */ clientId="",/** What was printed as the client when this was finalised. Later changes to the client leave it alone. */ billed=""; boolean imperial; /** It was finalised while three decimals were still in use. */ boolean exact; /** Percent taken off the total; null for none. */ BigDecimal discount;
        /** It measures all work to date, and what earlier bills have billed is subtracted. Bills from before 2.6 do not. */ boolean net; /** The bills subtracted, as they are printed, and those left out because they are not finalised. */ final List<String> earlier=new ArrayList<>(),waiting=new ArrayList<>();
        final List<Entry> entries=new ArrayList<>();
        Book(String id,long created) { this.id=id; this.created=created; }
        Entry entry(String key) { for(Entry entry:entries) if(entry.item.key.equals(key)) return entry; return null; }
    }

    /** What an item comes to. The amount is null while a rate is missing or a measurement does not suit the unit. */
    static final class Sum { /** All that is measured, and what of it this bill bills. */ BigDecimal measured=BigDecimal.ZERO,quantity=BigDecimal.ZERO,amount; int wrong; /** Something was subtracted. */ boolean less; }
    static final class Total { /** Before the discount, the discount, and what is left to pay. */ BigDecimal gross=BigDecimal.ZERO,less=BigDecimal.ZERO,amount; /** Items that could not be billed. */ int open; }

    private Cobit() { }

    /** How this item is measured and billed. */
    static Unit unit(Item item) { return new Unit(unit(item.unit),item); }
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
            product=product.multiply(unit.billed(i-2,side),MATH); dimensions++;
            if(unit.steel && i==3) product=product.multiply(side,MATH);
        }
        if(dimensions==0 && nos==null) return null;
        // Steel that was weighed.
        if(dimensions==0 && unit.steel) return product.setScale(unit.decimals,RoundingMode.HALF_UP);
        if(dimensions!=unit.dimensions) throw new IllegalArgumentException(needs(unit));
        return product.divide(unit.size,MATH).setScale(unit.decimals,RoundingMode.HALF_UP);
    }

    static String needs(Unit unit) {
        return unit.name+" needs "+(unit.steel?"a length and a bar dia, or only the weight under Nos":unit.dimensions==0?"only Nos":unit.dimensions==1?"one length":unit.dimensions==2?"two lengths":"three lengths");
    }

    static Sum sum(Entry entry) {
        Sum sum=new Sum(); Unit unit=unit(entry.item); boolean any=false;
        for(Row row:entry.rows) try {
            if(row.mark.gone()) continue;
            BigDecimal quantity=quantity(row.cells,unit);
            if(quantity!=null) { sum.measured=sum.measured.add(quantity); any=true; }
        } catch(IllegalArgumentException | ArithmeticException error) { sum.wrong++; }
        sum.quantity=sum.measured;
        // An item that is not measured yet has not shrunk to nothing.
        if(any && entry.clash) sum.wrong++;
        if(any && entry.before!=null) { sum.quantity=sum.measured.subtract(entry.before); sum.less=true; }
        if(sum.wrong==0 && entry.item.rate!=null) sum.amount=sum.quantity.multiply(entry.item.rate).setScale(2,RoundingMode.HALF_UP);
        return sum;
    }

    /** Whether earlier bills can be subtracted from this one: from a running or a final bill, but a first and final one has none before it. */
    static boolean follows(Book book) { return book.kind.equals("running") || book.kind.equals("final"); }
    /** The same name of work for the same client. */
    private static boolean sameWork(Book one,Book other) {
        if(!Client.same(one.work,other.work)) return false;
        return !one.clientId.isEmpty() && one.clientId.equals(other.clientId) || one.client.trim().equalsIgnoreCase(other.client.trim());
    }
    private static boolean earlier(Book one,Book other) { int by=one.date.compareTo(other.date); return by<0 || by==0 && one.created<other.created; }
    private static boolean corrects(Book copy,Book original) { return correction(copy) && copy.of.equals(label(original)) && copy.number.startsWith(original.number+"-C") && sameWork(copy,original); }
    /**
     * Finds what earlier bills have billed, among all there are. Those that count are finalised running bills of the same work and client with an
     * earlier date, or made earlier on the same day. The latest finalised correction copy of one stands in its place.
     */
    static void subtract(Book book,List<Book> all) {
        book.earlier.clear(); book.waiting.clear(); for(Entry entry:book.entries) { entry.before=null; entry.clash=false; }
        if(!book.net || !follows(book)) return;
        // A correction copy stands where its original does.
        Book place=book; if(correction(book)) for(Book other:all) if(!correction(other) && corrects(book,other)) place=other;
        List<Book> before=new ArrayList<>(); for(Book other:all) if(!other.id.equals(book.id) && !other.id.equals(place.id) && other.kind.equals("running") && !correction(other) && sameWork(other,book) && earlier(other,place)) before.add(other);
        before.sort((a,b)->a.date.equals(b.date)?Long.compare(a.created,b.created):a.date.compareTo(b.date));
        for(Book other:before) {
            if(!locked(other)) { book.waiting.add(dated(other)); continue; }
            Book counts=other; for(Book copy:all) if(!copy.id.equals(book.id) && locked(copy) && corrects(copy,other) && (counts==other || copy.created>counts.created)) counts=copy;
            book.earlier.add(dated(counts));
            for(Entry billed:counts.entries) {
                Sum sum=sum(billed); if(sum.amount==null || sum.quantity.signum()==0) continue;
                Entry here=book.entry(billed.item.key);
                // The same item from another list has another key.
                if(here==null) for(Entry entry:book.entries) if(here==null && Client.same(entry.item.name,billed.item.name) && unit(entry.item).name.equals(unit(billed.item).name) && counts.entry(entry.item.key)==null) here=entry;
                if(here==null) continue;
                BigDecimal quantity=turned(sum.quantity,unit(billed.item),unit(here.item)); if(quantity==null) here.clash=true; else here.before=here.before==null?quantity:here.before.add(quantity);
            }
        }
    }
    private static String dated(Book book) { return label(book)+" of "+BillPdf.day(book.date); }
    /** A quantity in another unit; null if one does not turn into the other. */
    private static BigDecimal turned(BigDecimal quantity,Unit from,Unit to) {
        if(from.name.equals(to.name)) return quantity.setScale(to.decimals,RoundingMode.HALF_UP);
        if(from.dimensions==0 || from.dimensions!=to.dimensions || from.steel || to.steel) return null;
        return quantity.multiply(from.size,MATH).divide(to.size,MATH).setScale(to.decimals,RoundingMode.HALF_UP);
    }
    /** What was taken off an item, for the line under it; empty if nothing was. */
    static String lessBefore(Entry entry) {
        Sum sum=sum(entry); Unit unit=unit(entry.item);
        if(entry.clash) return "Billed before in another unit, so it cannot be subtracted";
        return sum.less && sum.wrong==0?"To date "+figure(sum.measured,unit)+", less billed before "+figure(entry.before,unit):"";
    }

    /** What to say when an item comes to less than was billed of it; empty if none does. */
    static String shrunk(Book book) {
        for(Entry entry:book.entries) { Sum sum=sum(entry); if(sum.less && sum.quantity.signum()<0) return "Less is measured than was billed before. If this bill has new work only, choose that, and nothing is subtracted."; }
        return "";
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
            if(item==null || item.rate==null && entry.item.rate!=null) missing++; else { int round=entry.item.round; entry.item=item.copy(); entry.item.round=round; }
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
        return typed(before,imperial,typed,new Item(""));
    }
    static String[] typed(String[] before,boolean imperial,String[] typed,Item item) {
        String[] cells=before==null?new String[]{"","","","",""}:before.clone();
        cells[0]=typed[0].trim();
        for(int i=1;i<5;i++) {
            String text=plain(typed[i]);
            if(text.length()>40) throw new IllegalArgumentException("Too long");
            if(i==1) { Measurement.count(text); cells[1]=text; continue; }
            if(text.equals(plain(length(item,i,cells[i],imperial)))) continue;
            BigDecimal value=item.shape.read(item.unit,item.name,i,text,imperial);
            cells[i]=value==null?"":value.toPlainString();
            String name=item.shape.names(item.unit,item.name)[i-2]; cells[0]=Measurement.noted(cells[0],name==null?new String[]{"Length","Breadth","Height"}[i-2]:name,text);
        }
        if(before!=null && Mark.sizes(before,cells)) return cells;
        return item.shape.settle(item.unit,item.name,cells);
    }
    /** A PC keyboard has other signs than ours. Between feet and inches a hyphen only joins. */
    private static String plain(String text) {
        return text.trim().replaceAll("[xX*]","×").replaceAll("^-|(?<!')\\s*-\\s*|(?<=')\\s+-\\s+","−");
    }
    static String length(Item item,int cell,String stored,boolean imperial) { return item.shape.show(item.unit,item.name,cell,stored,imperial); }
    /** A size as it is billed, rounded up if that is asked for. */
    static String billed(Item item,int cell,String stored,boolean imperial) { return stored.isEmpty()?"":length(item,cell,unit(item).billed(cell-2,metres(stored)).toPlainString(),imperial); }
    /** Whether rounding changes any size of this measurement. */
    static boolean grown(Item item,String[] cells) { Unit unit=unit(item); if(unit.round!=null) for(int i=2;i<5;i++) if(!cells[i].isEmpty() && unit.billed(i-2,metres(cells[i])).subtract(metres(cells[i])).abs().compareTo(new BigDecimal("0.0001"))>0) return true; return false; }
    /** Nos and sizes as they are multiplied, those left out aside. */
    static String sizes(Item item,String[] cells,boolean imperial,boolean billed) {
        StringBuilder text=new StringBuilder(cells[1]);
        for(int i=2;i<5;i++) if(!cells[i].isEmpty()) text.append(text.length()==0?"":" × ").append(billed?billed(item,i,cells[i],imperial):length(item,i,cells[i],imperial));
        return text.toString();
    }
    static String length(String stored,boolean imperial) { return Measurement.format(metres(stored),imperial); }
}

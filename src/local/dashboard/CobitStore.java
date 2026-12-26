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
    private static final String BOOK="book-", LIST="list-", PROFILE="profile", LOGO="logo", TERMS="terms", CLIENT="client-", CONTRACT="contract-", UNITS="units", SHEET="material-";
    private final SharedPreferences data;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Set<Runnable> watchers=new CopyOnWriteArraySet<>();
    private long change=System.currentTimeMillis();
    private final Runnable backup;
    final Trades trades; final Materials materials;

    private CobitStore(Context context) {
        trades=new Trades(asset(context,"items.txt")); materials=new Materials(asset(context,"materials.txt"));
        data=Vault.open(context,"cobit"); backup=()->DailyBackup.run(context);
        if(!data.contains(UNITS)) unitsOfLatest();
        codes();
    }

    private static String asset(Context context,String name) {
        try(java.io.InputStream from=context.getAssets().open(name)) { java.io.ByteArrayOutputStream all=new java.io.ByteArrayOutputStream(); byte[] part=new byte[8192]; for(int n;(n=from.read(part))>0;) all.write(part,0,n); return all.toString("UTF-8"); }
        catch(java.io.IOException broken) { throw new IllegalStateException(broken); }
    }

    /** Runs on the main thread after every change, wherever it was made. */
    void watch(Runnable watcher) { watchers.add(watcher); }
    void leave(Runnable watcher) { watchers.remove(watcher); }
    synchronized long change() { return change; }

    /** Lengths are typed and shown in feet and inches rather than metres, in everything that is not finalised. */
    synchronized boolean imperial() { return !"metric".equals(data.getString(UNITS,"")); }
    synchronized void setImperial(boolean on) {
        if(!data.edit().putString(UNITS,on?"imperial":"metric").commit()) throw new IllegalStateException("The phone could not store this");
        changed();
    }
    /** Until 1.6 every bill had units of its own, and a new one took those of the latest. */
    private void unitsOfLatest() {
        Cobit.Book latest=null;
        for(java.util.Map.Entry<String,?> one:data.getAll().entrySet()) if(one.getKey().startsWith(BOOK)) { Cobit.Book book=book(one.getKey().substring(BOOK.length()),(String)one.getValue()); if(book!=null && (latest==null || book.created>latest.created)) latest=book; }
        if(latest!=null) data.edit().putString(UNITS,latest.imperial?"imperial":"metric").commit();
    }

    static String id() { return UUID.randomUUID().toString(); }

    synchronized List<Cobit.Book> books() {
        List<Cobit.Book> books=stored(); for(Cobit.Book book:books) if(!Cobit.locked(book)) Cobit.subtract(book,books);
        books.sort((a,b)->Long.compare(b.created,a.created));
        return books;
    }

    /** The contractor's own first, then version 0 of each chosen trade. */
    synchronized List<Cobit.ItemList> lists() { List<Cobit.ItemList> lists=own(); for(Trades.Trade trade:trades.chosen(chosen())) lists.add(trades.list(trade.list.id)); return lists; }
    /** Null until trades are chosen, which stands for all of them. */
    private String chosen() { return profile().get("trades"); }
    List<Trades.Trade> chosenTrades() { return trades.chosen(chosen()); }
    synchronized void setTrade(String id,boolean on) {
        List<String> now=new ArrayList<>(); for(Trades.Trade one:trades.all.values()) if(one.id.equals(id)?on:chosenTrades().contains(one)) now.add(one.id);
        editProfile(profile->profile.put("trades",String.join(",",now)));
    }

    /** Newest list first, its versions together with the highest on top. */
    synchronized List<Cobit.ItemList> own() {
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

    /** All of them, with what earlier bills have billed as it was last stored. */
    private List<Cobit.Book> stored() {
        List<Cobit.Book> books=new ArrayList<>();
        for(String key:data.getAll().keySet()) if(key.startsWith(BOOK)) { Cobit.Book book=stored(key.substring(BOOK.length())); if(book!=null) books.add(book); }
        return books;
    }
    /** Null if there is none, or it cannot be read. What earlier bills have billed is looked up anew until it is finalised, and then stays. */
    synchronized Cobit.Book book(String id) { Cobit.Book book=stored(id); if(book!=null && !Cobit.locked(book)) Cobit.subtract(book,book.net?stored():new ArrayList<>()); return book; }
    private Cobit.Book stored(String id) {
        Cobit.Book book=book(id,data.getString(BOOK+id,null));
        // A finalised one stays in the units it was finalised in.
        if(book!=null && !Cobit.locked(book)) book.imperial=imperial();
        return book==null?null:Cobit.settle(book);
    }
    private static Cobit.Book book(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text);
            Cobit.Book book=new Cobit.Book(id,from.getLong("created"));
            book.work=from.getString("work"); book.client=from.getString("client"); book.number=from.getString("number");
            book.contractor=from.getString("contractor"); book.date=from.getString("date"); book.imperial=from.getBoolean("imperial");
            book.rates=from.getString("rates"); book.list=from.getString("list"); book.kind=Cobit.kind(from.optString("kind"))[0];
            book.status=Cobit.status(from.optString("status"))[0]; book.from=from.optString("from"); book.clientId=from.optString("clientId"); book.billed=from.optString("billed"); book.sheet=from.optString("sheet"); book.of=from.optString("of"); book.exact=Cobit.locked(book) && from.optInt("places",3)==3; book.discount=Cobit.percent(from.optString("discount")); book.net=from.optBoolean("net");
            JSONArray earlier=from.optJSONArray("earlier"); if(earlier!=null) for(int i=0;i<earlier.length();i++) book.earlier.add(earlier.getString(i));
            JSONArray entries=from.getJSONArray("entries");
            for(int i=0;i<entries.length();i++) {
                JSONObject one=entries.getJSONObject(i);
                Cobit.Entry entry=new Cobit.Entry(item(one.getJSONObject("item"))); String before=one.optString("before"); if(!before.isEmpty()) entry.before=new BigDecimal(before); entry.clash=one.optBoolean("clash");
                JSONArray rows=one.getJSONArray("rows");
                for(int r=0;r<rows.length();r++) {
                    JSONObject row=rows.getJSONObject(r); JSONArray cells=row.getJSONArray("cells");
                    String[] values=new String[5];
                    for(int c=0;c<5;c++) values[c]=cells.getString(c);
                    // Throws if a figure is not one.
                    Measurement.count(values[1]); for(int c=2;c<5;c++) if(!values[c].isEmpty()) new BigDecimal(values[c]);
                    Cobit.Row taken=new Cobit.Row(row.getString("id"),values); taken.mark=Mark.read(row,entry.item.key,values,new int[1]); entry.rows.add(taken);
                }
                book.entries.add(entry);
            }
            return book;
        } catch(JSONException | IllegalArgumentException | ArithmeticException error) { Log.w("Cobit","Could not read a bill",error); return null; }
    }

    synchronized Cobit.ItemList list(String id) { return Trades.is(id)?trades.list(id):list(id,data.getString(LIST+id,null)); }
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

    /** A new bill or estimate, with the item list of the latest one. Each of the two is numbered by itself, from 1 in every financial year. */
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
    /** A copy whose changes are marked. Null if the original is gone. */
    synchronized Cobit.Book correct(String id) {
        Cobit.Book from=book(id); if(from==null) return null;
        if(Cobit.correction(from)) throw new SiteBill.No("This is a correction copy already.");
        Cobit.Book copy=fresh(Cobit.estimate(from)); int count=1; for(Cobit.Book other:books()) if(other.number.startsWith(from.number+"-C") && other.of.equals(Cobit.label(from))) count++;
        copy.imperial=from.imperial; Cobit.correct(from,copy,count); write(copy);
        return copy;
    }
    private Cobit.Book fresh(boolean estimate) {
        Cobit.Book book=new Cobit.Book(id(),System.currentTimeMillis()); if(estimate) book.kind=Cobit.ESTIMATE; book.net=!estimate;
        List<Cobit.Book> before=books(); List<Cobit.ItemList> lists=lists();
        book.imperial=imperial();
        book.date=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).toString(); int number=0;
        for(Cobit.Book other:before) if(Cobit.estimate(other)==estimate && Cobit.year(other.date).equals(Cobit.year(book.date)) && other.number.matches("\\d{1,8}")) number=Math.max(number,Integer.parseInt(other.number));
        book.number=String.valueOf(number+1);
        Cobit.ItemList list=before.isEmpty()?null:list(before.get(0).list);
        // Version 0 only if there is no doubt which trade it is.
        if(list==null && !lists.isEmpty() && (!Trades.is(lists.get(0).id) || lists.size()==1)) list=lists.get(0);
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
        String client=book.client; change.accept(book);
        if(!book.client.equals(client)) book.clientId=clientId(book.client);
        write(book);
        return true;
    }
    synchronized boolean setStatus(String id,String status) {
        Cobit.Book book=book(id);
        if(book==null) return false;
        boolean locked=Cobit.locked(book); book.status=Cobit.status(status)[0]; if(!Cobit.locked(book)) book.exact=false;
        if(Cobit.locked(book)!=locked) book.billed=locked?"":Client.block(book.client,book.clientId.isEmpty()?null:client(book.clientId));
        write(book);
        return true;
    }
    synchronized boolean editList(String id,Consumer<Cobit.ItemList> change) {
        Cobit.ItemList list=Trades.is(id)?null:list(id);
        if(list==null) return false;
        change.accept(list); write(list);
        return true;
    }

    // Clients

    /** By name. */
    synchronized List<Client> clients() {
        List<Client> clients=new ArrayList<>();
        for(String key:data.getAll().keySet()) if(key.startsWith(CLIENT)) { Client client=client(key.substring(CLIENT.length())); if(client!=null) clients.add(client); }
        clients.sort((a,b)->a.name().compareToIgnoreCase(b.name()));
        return clients;
    }
    synchronized Client client(String id) { return client(id,data.getString(CLIENT+id,null)); }
    private static Client client(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text); Client client=new Client(id,from.getLong("created"));
            for(String[] field:Client.FIELDS) client.fields.put(field[0],from.optString(field[0]));
            return client;
        } catch(JSONException error) { Log.w("Cobit","Could not read a client",error); return null; }
    }
    /** The client of this name, or empty if there is none in the list. */
    synchronized String clientId(String name) { for(Client client:clients()) if(Client.same(client.get("name"),name)) return client.id; return ""; }

    /** Adds a client or changes one. A new name goes into everything of theirs that is not finalised; what already has the name becomes theirs. */
    synchronized String saveClient(String id,java.util.Map<String,String> typed) {
        Client client=id.isEmpty()?new Client(id(),System.currentTimeMillis()):client(id);
        if(client==null) return null;
        String before=client.get("name"); java.util.Map<String,String> was=new java.util.HashMap<>(client.fields); client.fields.putAll(typed); String name=client.get("name");
        put(CLIENT+client.id,with(new JSONObject(client.fields),client.created));
        if(name.isEmpty()) return client.id;
        for(Cobit.Book book:books()) {
            boolean theirs=book.clientId.equals(client.id) || book.clientId.isEmpty() && (Client.same(book.client,name) || Client.same(book.client,before));
            if(!theirs || book.clientId.equals(client.id) && book.client.equals(name)) continue;
            book.clientId=client.id; if(!Cobit.locked(book)) book.client=name; write(book);
        }
        for(Contract contract:contracts()) {
            boolean theirs=contract.clientId.equals(client.id) || contract.clientId.isEmpty() && (Client.same(contract.get("client"),name) || Client.same(contract.get("client"),before));
            if(!theirs) continue;
            contract.clientId=client.id;
            if(!contract.locked()) {
                contract.fields.put("client",name);
                // What was typed into the contract itself stays.
                for(String field:PLACE) if(contract.get(field).isEmpty() || contract.get(field).equals(was.get(field))) contract.fields.put(field,client.get(field));
            }
            write(contract);
        }
        if(!before.isEmpty() && !before.equals(name)) for(Cobit.ItemList list:own()) if(Client.same(list.client,before)) { list.client=name; write(list); }
        return client.id;
    }
    private static JSONObject with(JSONObject fields,long created) { try { return fields.put("created",created); } catch(JSONException impossible) { throw new IllegalStateException(impossible); } }
    /** Their bills and contracts keep the name. */
    synchronized void deleteClient(String id) {
        for(Cobit.Book book:books()) if(book.clientId.equals(id)) { book.clientId=""; write(book); }
        for(Contract contract:contracts()) if(contract.clientId.equals(id)) { contract.clientId=""; write(contract); }
        data.edit().remove(CLIENT+id).commit(); changed();
    }

    // Contracts

    /** Newest first, the versions of one together with the highest on top. */
    synchronized List<Contract> contracts() {
        List<Contract> contracts=new ArrayList<>(); java.util.Map<String,Long> newest=new java.util.HashMap<>();
        for(String key:data.getAll().keySet()) if(key.startsWith(CONTRACT)) {
            Contract contract=contract(key.substring(CONTRACT.length()));
            if(contract!=null) { contracts.add(contract); newest.merge(contract.family,contract.created,Math::max); }
        }
        contracts.sort((a,b)->a.family.equals(b.family)?b.version-a.version
            :newest.get(a.family).equals(newest.get(b.family))?a.family.compareTo(b.family):Long.compare(newest.get(b.family),newest.get(a.family)));
        return contracts;
    }
    synchronized List<Contract> versions(String family) { List<Contract> all=contracts(); all.removeIf(one->!one.family.equals(family)); return all; }
    /** The levels changed since the version before, or null if this is the first there is. */
    synchronized List<String> changes(Contract contract) {
        for(Contract one:versions(contract.family)) if(one.version<contract.version) return contract.changes(one);
        return null;
    }
    synchronized Contract contract(String id) { return contract(id,data.getString(CONTRACT+id,null)); }
    private static Contract contract(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text);
            Contract contract=new Contract(id,from.getString("family"),from.getInt("version"),from.getLong("created"));
            contract.type=Contract.type(from.getString("type"))[0]; contract.status=Cobit.status(from.getString("status"))[0]; contract.date=from.getString("date"); contract.clientId=from.optString("clientId"); contract.discount=Cobit.percent(from.optString("discount")); contract.from=from.optString("from"); contract.code=from.optString("code");
            JSONObject fields=from.getJSONObject("fields"); for(String[] field:Contract.FIELDS) contract.fields.put(field[0],fields.optString(field[0]));
            JSONArray lines=from.getJSONArray("lines"),materials=from.getJSONArray("materials"),clauses=from.getJSONArray("clauses");
            for(int i=0;i<lines.length();i++) { JSONObject one=lines.getJSONObject(i); contract.lines.add(new Contract.Line(item(one.getJSONObject("item")),Contract.quantity(one.getString("quantity")))); }
            for(int i=0;i<materials.length();i++) { JSONObject one=materials.getJSONObject(i); contract.materials.add(new Contract.Material(one.getString("id"),one.getString("name"),one.getString("grade"),one.getBoolean("byClient"))); }
            for(int i=0;i<clauses.length();i++) { JSONObject one=clauses.getJSONObject(i); contract.clauses.add(new Contract.Clause(one.getString("id"),one.getString("title"),one.getString("text"))); }
            boolean exact=contract.locked() && from.optInt("places",3)==3; for(Contract.Line line:contract.lines) line.item.exact=exact;
            return contract;
        } catch(JSONException | IllegalArgumentException error) { Log.w("Cobit","Could not read a contract",error); return null; }
    }
    private void write(Contract contract) {
        try {
            JSONArray lines=new JSONArray(),materials=new JSONArray(),clauses=new JSONArray();
            for(Contract.Line one:contract.lines) lines.put(new JSONObject().put("item",json(one.item)).put("quantity",one.quantity==null?"":one.quantity.toPlainString()));
            for(Contract.Material one:contract.materials) materials.put(new JSONObject().put("id",one.id).put("name",one.name).put("grade",one.grade).put("byClient",one.byClient));
            for(Contract.Clause one:contract.clauses) clauses.put(new JSONObject().put("id",one.id).put("title",one.title).put("text",one.text));
            boolean exact=false; for(Contract.Line line:contract.lines) exact|=line.item.exact;
            put(CONTRACT+contract.id,new JSONObject().put("places",exact?3:2).put("created",contract.created).put("family",contract.family).put("version",contract.version).put("type",contract.type).put("status",contract.status).put("date",contract.date)
                .put("clientId",contract.clientId).put("discount",Cobit.percent(contract.discount)).put("from",contract.from).put("code",contract.code).put("fields",new JSONObject(contract.fields)).put("lines",lines).put("materials",materials).put("clauses",clauses));
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }

    /** A new contract with the usual materials and terms of its type; with the work and quantities of an estimate, if one is named. */
    synchronized Contract addContract(String type,String estimate) {
        String id=id(); Contract contract=new Contract(id,id,1,System.currentTimeMillis());
        contract.type=Contract.type(type)[0]; contract.template(CobitStore::id); contract.date=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).toString();
        int number=0;
        for(Contract other:contracts()) if(Cobit.year(other.date).equals(Cobit.year(contract.date)) && other.get("number").matches("\\d{1,8}")) number=Math.max(number,Integer.parseInt(other.get("number")));
        contract.fields.put("number",String.valueOf(number+1)); contract.code=SiteBill.code(contract.date,contracts());
        Cobit.Book from=estimate.isEmpty()?null:book(estimate);
        if(from!=null) {
            contract.from=Cobit.label(from); contract.discount=from.discount; contract.fields.put("work",from.work); contract.fields.put("client",from.client); contract.clientId=from.clientId; fill(contract);
            for(Cobit.Entry entry:from.entries) { Cobit.Sum sum=Cobit.sum(entry); contract.lines.add(new Contract.Line(entry.item.copy(),sum.wrong>0 || sum.quantity.signum()<=0?null:sum.quantity)); }
        }
        write(contract);
        return contract;
    }
    /** The fields of a contract that come with its client. */
    private static final String[] PLACE={"address","registration"};
    /** Puts the address and registration of its client into a contract that has none. */
    private void fill(Contract contract) {
        Client client=contract.clientId.isEmpty()?null:client(contract.clientId); if(client==null) return;
        for(String field:PLACE) if(contract.get(field).isEmpty()) contract.fields.put(field,client.get(field));
    }
    /** False if it is gone. A finalised one is not changed, but can have a next version. */
    synchronized boolean editContract(String id,Consumer<Contract> change) {
        Contract contract=contract(id); if(contract==null) return false;
        if(contract.locked()) throw new Cobit.Finalised();
        java.util.Map<String,String> was=new java.util.HashMap<>(contract.fields); Client before=contract.clientId.isEmpty()?null:client(contract.clientId); change.accept(contract);
        if(!contract.get("client").equals(was.get("client"))) {
            contract.clientId=clientId(contract.get("client")); boolean listed=!contract.clientId.isEmpty();
            // Another client does not live at the address of the first. One typed for a client who is not in the list stays while the name is put right.
            for(String field:PLACE) if(contract.get(field).equals(was.get(field)) && (listed || before!=null && contract.get(field).equals(before.get(field)))) contract.fields.put(field,"");
            fill(contract);
        }
        write(contract);
        return true;
    }
    synchronized boolean setContractStatus(String id,String status) {
        Contract contract=contract(id); if(contract==null) return false;
        contract.status=Cobit.status(status)[0]; if(!contract.locked()) for(Contract.Line line:contract.lines) line.item.exact=false; write(contract);
        return true;
    }
    /** The next version of this contract, as a draft. Null if it is gone. */
    synchronized Contract nextVersion(String id) {
        Contract contract=contract(id); if(contract==null) return null;
        Contract next=new Contract(id(),contract.family,versions(contract.family).get(0).version+1,System.currentTimeMillis()); next.take(contract);
        write(next);
        return next;
    }
    /** Until 1.8 contracts had no project code. They get theirs in the order they were made. */
    private void codes() {
        List<Contract> all=contracts(); all.sort((a,b)->Long.compare(a.created,b.created));
        for(Contract one:all) if(one.code.isEmpty()) {
            for(Contract other:all) if(other.family.equals(one.family) && !other.code.isEmpty()) one.code=other.code;
            if(one.code.isEmpty()) one.code=SiteBill.code(one.date,all);
            write(one);
        }
    }

    // Measurements from the site

    /** What a file of measurements comes to: the bill as it would be, the one it would replace the measurements of, and the contract. */
    static final class Arrival { Contract contract,newer; Cobit.Book before,bill; }
    /** Changes nothing. Throws, with a message for the user, if the file cannot be billed here. */
    synchronized Arrival arrival(SiteFile file) {
        Arrival here=new Arrival(); List<Contract> all=contracts(); here.contract=SiteBill.contract(file,all); here.newer=SiteBill.newer(here.contract,all);
        for(Cobit.Book book:books()) if(book.sheet.equals(file.sheet)) here.before=book;
        if(here.before!=null && Cobit.locked(here.before)) throw new SiteBill.No("These measurements are billed already, in "+Cobit.label(here.before)+", which is finalised.");
        if(here.before==null) { here.bill=fresh(false); here.bill.net=false; SiteBill.fill(here.bill,here.contract,file); }
        else { here.bill=book(here.before.id); SiteBill.measure(here.bill,here.contract,file); }
        if(file.correction()) {
            Cobit.Book first=null; for(Cobit.Book book:books()) if(book.sheet.equals(file.of)) first=book;
            here.bill.of=first==null?"measurements not billed here":Cobit.label(first);
            if(first!=null && here.before==null) { int count=1; for(Cobit.Book other:books()) if(other.of.equals(here.bill.of)) count++; here.bill.kind=first.kind; here.bill.net=first.net; here.bill.number=first.number+"-C"+count; }
        }
        Cobit.settle(here.bill); Cobit.subtract(here.bill,stored());
        return here;
    }
    /** Makes the bill, or puts the measurements into the one made from an earlier copy, and returns it. */
    synchronized Cobit.Book receive(SiteFile file) { Cobit.Book bill=arrival(file).bill; write(bill); return bill; }

    synchronized void deleteContract(String id) { data.edit().remove(CONTRACT+id).commit(); changed(); }

    // Material lists

    synchronized List<Materials.Sheet> sheets() {
        List<Materials.Sheet> sheets=new ArrayList<>(); for(String key:data.getAll().keySet()) if(key.startsWith(SHEET)) { Materials.Sheet sheet=sheet(key.substring(SHEET.length())); if(sheet!=null) sheets.add(sheet); }
        sheets.sort((a,b)->Long.compare(b.created,a.created)); return sheets;
    }
    synchronized Materials.Sheet sheet(String id) { return sheet(id,data.getString(SHEET+id,null)); }
    private static Materials.Sheet sheet(String id,String text) {
        if(text==null) return null;
        try {
            JSONObject from=new JSONObject(text); Materials.Sheet sheet=new Materials.Sheet(id,from.getLong("created"));
            sheet.trade=from.optString("trade"); sheet.work=from.optString("work"); sheet.client=from.optString("client"); sheet.clientId=from.optString("clientId"); sheet.number=from.optString("number"); sheet.date=from.optString("date");
            JSONArray lines=from.getJSONArray("lines");
            for(int i=0;i<lines.length();i++) {
                JSONObject one=lines.getJSONObject(i); Materials.Line line=new Materials.Line(one.getString("id"),one.optString("kind"));
                line.name=one.getString("name"); line.unit=one.optString("unit"); line.standard=one.optString("standard"); line.make=one.optString("make"); line.model=one.optString("model"); line.note=one.optString("note"); line.quantity=Contract.quantity(one.optString("quantity"));
                JSONArray specs=one.getJSONArray("specs"); for(int s=0;s<specs.length();s++) line.specs.put(specs.getJSONArray(s).getString(0),specs.getJSONArray(s).getString(1)); sheet.lines.add(line);
            }
            return sheet;
        } catch(JSONException | IllegalArgumentException error) { Log.w("Cobit","Could not read a material list",error); return null; }
    }
    private void write(Materials.Sheet sheet) {
        try {
            JSONArray lines=new JSONArray();
            for(Materials.Line one:sheet.lines) { JSONArray specs=new JSONArray(); for(java.util.Map.Entry<String,String> spec:one.specs.entrySet()) specs.put(new JSONArray().put(spec.getKey()).put(spec.getValue()));
                lines.put(new JSONObject().put("id",one.id).put("kind",one.kind).put("name",one.name).put("unit",one.unit).put("standard",one.standard).put("make",one.make).put("model",one.model).put("note",one.note).put("quantity",one.quantity==null?"":one.quantity.toPlainString()).put("specs",specs)); }
            put(SHEET+sheet.id,new JSONObject().put("created",sheet.created).put("trade",sheet.trade).put("work",sheet.work).put("client",sheet.client).put("clientId",sheet.clientId).put("number",sheet.number).put("date",sheet.date).put("lines",lines));
        } catch(JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    /** An empty list, for the work and client of a contract if there is one. */
    synchronized Materials.Sheet addSheet(Contract contract) {
        Materials.Sheet sheet=new Materials.Sheet(id(),System.currentTimeMillis()); int number=0; for(Materials.Sheet other:sheets()) if(other.number.matches("\\d{1,8}")) number=Math.max(number,Integer.parseInt(other.number));
        sheet.number=String.valueOf(number+1); sheet.date=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).toString(); if(contract!=null) { sheet.work=contract.get("work"); sheet.client=contract.get("client"); sheet.clientId=contract.clientId; }
        write(sheet); return sheet;
    }
    synchronized boolean editSheet(String id,Consumer<Materials.Sheet> change) { Materials.Sheet sheet=sheet(id); if(sheet==null) return false; change.accept(sheet); sheet.clientId=clientId(sheet.client); write(sheet); return true; }
    synchronized void deleteSheet(String id) { data.edit().remove(SHEET+id).commit(); changed(); }

    /** Every field of Cobit.PROFILE, empty if not filled in. Until there is a profile, the name on the latest bill serves. */
    synchronized java.util.Map<String,String> profile() {
        java.util.Map<String,String> profile=new java.util.LinkedHashMap<>();
        String text=data.getString(PROFILE,null);
        JSONObject from=new JSONObject();
        if(text!=null) try { from=new JSONObject(text); } catch(JSONException error) { Log.w("Cobit","Could not read the profile",error); }
        for(String[] field:Cobit.PROFILE) profile.put(field[0],from.optString(field[0]));
        if(from.has("trades")) profile.put("trades",from.optString("trades"));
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
        boolean clients=false,contracts=false,sheets=false;
        for(java.util.Iterator<String> keys=documents.keys();keys.hasNext();) { String key=keys.next(); clients|=key.startsWith(CLIENT); contracts|=key.startsWith(CONTRACT); sheets|=key.startsWith(SHEET); }
        // A backup without a profile, a logo, terms, clients or contracts leaves the ones here alone.
        for(String key:data.getAll().keySet()) if(document(key) && (key.startsWith(BOOK) || key.startsWith(LIST) || key.startsWith(CLIENT) && clients || key.startsWith(SHEET) && sheets || key.startsWith(CONTRACT) && contracts || documents.has(key))) edit.remove(key);
        for(java.util.Iterator<String> keys=documents.keys();keys.hasNext();) {
            String key=keys.next(); Object text=documents.get(key);
            if(!document(key) || !(text instanceof String)) return false;
            edit.putString(key,(String)text);
        }
        boolean done=edit.commit();
        if(done && !documents.has(UNITS)) unitsOfLatest();
        if(done) codes();
        changed();
        return done;
    }
    /** What a stored document is: bill, estimate, list or company, damaged, or empty if it is none of COBIT's. */
    static String what(String key,String text) {
        if(!document(key)) return "";
        if(key.startsWith(BOOK)) { Cobit.Book book=book(key.substring(BOOK.length()),text); return book==null?"damaged":Cobit.estimate(book)?"estimate":"bill"; }
        if(key.startsWith(LIST)) return list(key.substring(LIST.length()),text)==null?"damaged":"list";
        if(key.startsWith(CLIENT)) return client(key.substring(CLIENT.length()),text)==null?"damaged":"client";
        if(key.startsWith(CONTRACT)) return contract(key.substring(CONTRACT.length()),text)==null?"damaged":"contract";
        if(key.startsWith(SHEET)) return sheet(key.substring(SHEET.length()),text)==null?"damaged":"material list";
        return key.equals(UNITS)?"setting":"company";
    }
    private static boolean document(String key) { return key.startsWith(BOOK) || key.startsWith(LIST) || key.startsWith(CLIENT) || key.startsWith(CONTRACT) || key.startsWith(SHEET) || key.equals(PROFILE) || key.equals(LOGO) || key.equals(TERMS) || key.equals(UNITS); }
    /** The same for as long as nothing is changed; empty while there is nothing worth a backup. */
    synchronized String mark() {
        java.util.TreeMap<String,Object> all=new java.util.TreeMap<>(data.getAll()); all.keySet().removeIf(key->!document(key));
        if(all.isEmpty() || all.size()==1 && all.containsKey(UNITS)) return "";
        try { return Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(all.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)),Base64.NO_WRAP); }
        catch(java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private void changed() { tell(); main.removeCallbacks(backup); main.postDelayed(backup,5*60*1000); }
    /** Has the pages drawn again, for news that is not in any document. */
    synchronized void tell() { change++; for(Runnable watcher:watchers) main.post(watcher); }

    private void write(Cobit.Book book) {
        try {
            JSONArray entries=new JSONArray();
            for(Cobit.Entry entry:book.entries) {
                JSONArray rows=new JSONArray();
                for(Cobit.Row row:entry.rows) { JSONObject one=new JSONObject().put("id",row.id).put("cells",new JSONArray(java.util.Arrays.asList(row.cells))); row.mark.write(one); rows.put(one); }
                entries.put(new JSONObject().put("item",json(entry.item)).put("before",entry.before==null?"":entry.before.toPlainString()).put("clash",entry.clash).put("rows",rows));
            }
            put(BOOK+book.id,new JSONObject().put("created",book.created).put("work",book.work).put("client",book.client).put("number",book.number)
                .put("contractor",book.contractor).put("date",book.date).put("imperial",book.imperial).put("rates",book.rates).put("list",book.list).put("kind",book.kind).put("status",book.status).put("from",book.from).put("clientId",book.clientId).put("billed",book.billed).put("sheet",book.sheet).put("of",book.of).put("places",book.exact?3:2).put("discount",Cobit.percent(book)).put("net",book.net).put("earlier",new JSONArray(book.earlier)).put("entries",entries));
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
        JSONObject one=new JSONObject().put("key",item.key).put("name",item.name).put("unit",item.unit).put("rate",item.rate==null?"":item.rate.toPlainString());
        if(!item.shape.plain()) one.put("form",item.shape.form).put("fixed",new JSONArray(java.util.Arrays.asList(item.shape.fixed)));
        return item.round==0?one:one.put("round",item.round);
    }
    private static Cobit.Item item(JSONObject from) throws JSONException {
        Cobit.Item item=new Cobit.Item(from.getString("key"));
        item.name=from.getString("name"); item.unit=from.getString("unit"); item.rate=Cobit.rate(from.getString("rate")); item.shape=SiteFile.shape(from); item.round=from.optInt("round");
        return item;
    }
}

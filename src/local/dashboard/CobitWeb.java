package local.dashboard;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * COBIT's page for a PC's browser, served from the phone over the local network. Nothing is answered without the code
 * that the phone shows; the browser then holds a secret for as long as the server runs.
 */
final class CobitWeb {
    private static final int FIRST_PORT=8080, LAST_PORT=8089, LARGEST=128*1024, LARGEST_FILE=24*1024*1024, TRIES=5;

    private static final class Refused extends Exception {
        final int code; Refused(int code,String message) { super(message); this.code=code; }
    }
    private static final class Answer {
        int code=200; String type="application/json; charset=utf-8"; byte[] body=new byte[0]; String extra="";
    }

    private final Context context;
    private final CobitStore store;
    private final Runnable changed;
    private final ServerSocket server;
    private final ExecutorService work=new ThreadPoolExecutor(2,16,30,TimeUnit.SECONDS,new SynchronousQueue<>(),new ThreadPoolExecutor.AbortPolicy());
    private final SecureRandom random=new SecureRandom();
    private final String secret;
    private final Tls tls;
    private String code;
    private int wrong;
    private volatile boolean paired;
    volatile long lastUse=System.currentTimeMillis();

    /** Starts listening. `changed` runs, on any thread, when the code or the connection state changes. */
    CobitWeb(Context context,Runnable changed) throws IOException {
        this.context=context; this.changed=changed; store=CobitStore.of(context);
        byte[] bytes=new byte[24]; random.nextBytes(bytes);
        StringBuilder hex=new StringBuilder(); for(byte b:bytes) hex.append(String.format(Locale.US,"%02x",b)); secret=hex.toString();
        newCode(); tls=new Tls(context,App.NAME,address());
        ServerSocket open=null;
        for(int port=FIRST_PORT;open==null;port++) {
            ServerSocket socket=new ServerSocket();
            try { socket.setReuseAddress(true); socket.bind(new InetSocketAddress(port),16); open=socket; }
            catch(IOException taken) { socket.close(); if(port==LAST_PORT) throw taken; }
        }
        server=open;
        new Thread(this::listen,"cobit-web").start();
    }

    int port() { return server.getLocalPort(); }
    synchronized String code() { return code; }
    String fingerprint() { return tls.fingerprint; }
    boolean paired() { return paired; }
    void stop() { try { server.close(); } catch(IOException ignored) { } work.shutdownNow(); }

    private synchronized void newCode() { code=String.format(Locale.US,"%06d",random.nextInt(1000000)); wrong=0; }

    /** This phone's address on the local network, or null. */
    static String address() {
        String found=null;
        try {
            for(NetworkInterface network:Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if(!network.isUp() || network.isLoopback()) continue;
                for(InetAddress address:Collections.list(network.getInetAddresses()))
                    if(address instanceof Inet4Address && address.isSiteLocalAddress() && (found==null || network.getName().startsWith("wlan"))) found=address.getHostAddress();
            }
        } catch(IOException | RuntimeException none) { }
        return found;
    }

    private void listen() {
        while(!server.isClosed()) try {
            Socket socket=server.accept();
            try { work.execute(()->serve(socket)); } catch(RuntimeException busy) { socket.close(); }
        } catch(IOException error) { if(!server.isClosed()) Log.w("Cobit","Could not accept",error); }
    }

    private void serve(Socket socket) {
        try(Socket open=socket) {
            open.setSoTimeout(10000);
            Socket secure=tls.secure(open); if(secure==null) return;
            Answer answer;
            try { answer=handle(new BufferedInputStream(secure.getInputStream())); }
            catch(Refused refused) { answer=say(refused.code,refused.getMessage()); }
            catch(IllegalArgumentException | ArithmeticException bad) { answer=say(422,readable(bad)); }
            catch(JSONException bad) { answer=say(400,"Bad request"); }
            OutputStream out=secure.getOutputStream();
            out.write(("HTTP/1.1 "+answer.code+" "+(answer.code==200?"OK":"Refused")+"\r\nContent-Type: "+answer.type+"\r\nContent-Length: "+answer.body.length
                +"\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\n"
                +"Content-Security-Policy: default-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; font-src 'self'; img-src 'self' data:; connect-src 'self'; form-action 'none'; base-uri 'none'\r\n"
                +(answer.extra.contains("Cache-Control")?"":"Cache-Control: no-store\r\n")+answer.extra+"\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(answer.body); out.flush(); secure.close();
        } catch(IOException gone) { /* The browser left. */ }
        catch(RuntimeException error) { Log.w("Cobit","Could not answer",error); }
    }

    private static String readable(RuntimeException error) {
        String message=error.getMessage();
        return message!=null && (error instanceof SiteBill.No || error instanceof Cobit.Sealed || message.startsWith("A bar dia") || message.startsWith("A rate") || message.startsWith("A discount") || message.startsWith("A quantity") || message.startsWith("It is finalised") || message.startsWith("Too long") || message.startsWith("Cannot divide"))?message:"That figure cannot be read";
    }

    private static Answer say(int code,String message) {
        Answer answer=new Answer(); answer.code=code;
        try { answer.body=new JSONObject().put("error",message).toString().getBytes(StandardCharsets.UTF_8); } catch(JSONException impossible) { }
        return answer;
    }
    private static Answer json(JSONObject value) { Answer answer=new Answer(); answer.body=value.toString().getBytes(StandardCharsets.UTF_8); return answer; }

    private static String line(InputStream in,int[] left) throws IOException, Refused {
        ByteArrayOutputStream line=new ByteArrayOutputStream();
        for(int c;(c=in.read())!='\n';) {
            if(c<0) throw new IOException("Closed");
            if(--left[0]<0) throw new Refused(431,"Request too long");
            if(c!='\r') line.write(c);
        }
        return line.toString("ISO-8859-1");
    }

    private Answer handle(InputStream in) throws IOException, Refused, JSONException {
        int[] left={16384};
        String[] first=line(in,left).split(" ");
        if(first.length!=3) throw new Refused(400,"Bad request");
        Map<String,String> headers=new HashMap<>();
        for(String line;!(line=line(in,left)).isEmpty();) { int colon=line.indexOf(':'); if(colon>0) headers.put(line.substring(0,colon).trim().toLowerCase(Locale.ROOT),line.substring(colon+1).trim()); }
        // Asked for by a name instead of its address, it may be another site's page trying to reach in.
        String host=headers.getOrDefault("host","");
        if(!host.matches("(\\d{1,3}(\\.\\d{1,3}){3}|localhost)(:\\d+)?")) throw new Refused(403,"Open COBIT by the address the phone shows");
        String path=first[1],query=""; int mark=path.indexOf('?');
        if(mark>=0) { query=path.substring(mark+1); path=path.substring(0,mark); }
        if(first[0].equals("GET")) {
            if(path.equals("/")) return asset("web/index.html","text/html; charset=utf-8",false);
            if(path.equals("/noto-sans.ttf")) return asset(Md.FACE,"font/ttf",true);
        }
        boolean known=false;
        for(String cookie:headers.getOrDefault("cookie","").split(";")) known|=MessageDigest.isEqual(cookie.trim().getBytes(StandardCharsets.UTF_8),("cobit="+secret).getBytes(StandardCharsets.UTF_8));
        JSONObject body=null;
        if(first[0].equals("POST")) {
            String origin=headers.get("origin");
            if(origin!=null && !origin.equals("https://"+host)) throw new Refused(403,"Another page asked");
            if(!headers.getOrDefault("content-type","").startsWith("application/json")) throw new Refused(415,"Bad request");
            int length;
            try { length=Integer.parseInt(headers.getOrDefault("content-length","")); } catch(NumberFormatException none) { throw new Refused(411,"Length required"); }
            if(length<0 || length>(known?LARGEST_FILE:LARGEST)) throw new Refused(413,"Too large");
            byte[] bytes=new byte[length];
            for(int at=0,count;at<length;at+=count) { count=in.read(bytes,at,length-at); if(count<0) throw new IOException("Closed"); }
            body=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
            if(path.equals("/api/pair")) return pair(body.getString("code"));
        } else if(!first[0].equals("GET")) throw new Refused(405,"Bad request");
        if(!known) throw new Refused(401,"Enter the code on the phone");
        // A page left open asks for changes by itself, which is not use.
        if(!path.equals("/api/change")) lastUse=System.currentTimeMillis();
        if(!paired) { paired=true; changed.run(); }
        if(body!=null) { if(path.equals("/api/do")) return json(act(body)); throw new Refused(404,"Not found"); }
        switch(path) {
            case "/api/state": return json(state());
            case "/api/book": return json(book(found(store.book(query(query,"id")))));
            case "/api/contract": return json(contract(found(store.contract(query(query,"id")))));
            case "/contract": { Contract contract=found(store.contract(query(query,"id"))); return pdf(BillPdf.named(BillPdf.fileName(contract),query.contains("plain=1")),query.contains("plain=1"),BillPdf.of(contract,store)); }
            case "/ratelist": {
                SiteFile list=SiteBill.rates(found(store.contract(query(query,"id"))),store.profile().get("name"),System.currentTimeMillis()); Answer answer=new Answer(); answer.type="application/json"; answer.body=list.text().getBytes(StandardCharsets.UTF_8);
                answer.extra="Content-Disposition: attachment; filename*=UTF-8''"+java.net.URLEncoder.encode(list.fileName(),"UTF-8").replace("+","%20")+"\r\n"; return answer;
            }
            case "/api/change": return json(new JSONObject().put("change",store.change()));
            case "/logo": {
                Answer answer=new Answer(); answer.body=found(store.logo()); answer.type=answer.body[0]==(byte)0xff?"image/jpeg":"image/png";
                return answer;
            }
            case "/pdf": { Cobit.Book book=found(store.book(query(query,"id"))); return pdf(BillPdf.named(BillPdf.fileName(book),query.contains("plain=1")),query.contains("plain=1"),BillPdf.of(book,store)); }
            case "/backup": {
                Answer answer=new Answer(); answer.type="application/json"; answer.body=BackupPassword.wrap(context,CobitBackup.text(store)).getBytes(StandardCharsets.UTF_8);
                answer.extra="Content-Disposition: attachment; filename=\""+CobitBackup.name()+"\"\r\n"; return answer;
            }
            case "/api/materials": return json(materials());
            case "/materials": { Materials.Sheet sheet=found(store.sheet(query(query,"id"))); return pdf(BillPdf.named(BillPdf.fileName(sheet),query.contains("plain=1")),query.contains("plain=1"),BillPdf.of(sheet,store)); }
            case "/quotation": { Cobit.ItemList list=found(store.list(query(query,"id"))); return pdf(BillPdf.named(BillPdf.fileName(list),query.contains("plain=1")),query.contains("plain=1"),BillPdf.of(list,store)); }
            default: throw new Refused(404,"Not found");
        }
    }

    private static Answer pdf(String name,boolean plain,java.util.function.Consumer<BillPdf> what) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream(); BillPdf.write(what,plain,out);
        Answer answer=new Answer(); answer.type="application/pdf"; answer.body=out.toByteArray();
        answer.extra="Content-Disposition: attachment; filename*=UTF-8''"+java.net.URLEncoder.encode(name,"UTF-8").replace("+","%20")+"\r\n";
        return answer;
    }

    private static String query(String query,String name) throws IOException {
        for(String part:query.split("&")) if(part.startsWith(name+"=")) return URLDecoder.decode(part.substring(name.length()+1),"UTF-8");
        return "";
    }
    private static <T> T found(T thing) throws Refused { if(thing==null) throw new Refused(404,"It is no longer there"); return thing; }

    private Answer asset(String name,String type,boolean keep) throws IOException {
        Answer answer=new Answer(); answer.type=type;
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); byte[] part=new byte[16384];
        try(InputStream in=context.getAssets().open(name)) { for(int count;(count=in.read(part))>0;) bytes.write(part,0,count); }
        answer.body=bytes.toByteArray();
        if(keep) answer.extra="Cache-Control: private, max-age=604800\r\n";
        return answer;
    }

    private synchronized Answer pair(String typed) throws Refused, JSONException {
        if(!MessageDigest.isEqual(typed.trim().getBytes(StandardCharsets.UTF_8),code.getBytes(StandardCharsets.UTF_8))) {
            // A few guesses, then the code is another one.
            if(++wrong>=TRIES) { newCode(); changed.run(); throw new Refused(403,"Wrong too often. The phone now shows a new code."); }
            throw new Refused(403,"That is not the code on the phone");
        }
        newCode(); paired=true; lastUse=System.currentTimeMillis(); changed.run();
        Answer answer=json(new JSONObject().put("done",true));
        answer.extra="Set-Cookie: cobit="+secret+"; Path=/; Secure; HttpOnly; SameSite=Strict\r\n";
        return answer;
    }

    // What the page shows. All arithmetic is done here, so that the PC and the phone cannot disagree.

    private JSONObject state() throws JSONException {
        long change=store.change();
        JSONArray books=new JSONArray(),lists=new JSONArray();
        for(Cobit.Book book:store.books()) books.put(new JSONObject().put("id",book.id).put("work",book.work).put("client",book.client).put("number",book.number)
            .put("clientId",book.clientId).put("label",Cobit.label(book)).put("estimate",Cobit.estimate(book)).put("status",book.status).put("year",Cobit.year(book.date)).put("date",BillPdf.day(book.date)).put("total",Cobit.money(Cobit.total(book).amount)).put("open",Cobit.total(book).open));
        for(Cobit.ItemList list:store.lists()) {
            JSONArray items=new JSONArray();
            for(Cobit.Item item:list.items) items.put(shape(new JSONObject(),item,store.imperial()).put("key",item.key).put("name",item.name).put("unit",item.unit).put("rate",item.rate==null?"":Cobit.money(item.rate)));
            lists.put(new JSONObject().put("trade",Trades.is(list.id)).put("id",list.id).put("name",list.name).put("version",list.version).put("title",list.title()).put("client",list.client).put("work",list.work).put("number",list.number).put("file",BillPdf.fileName(list)).put("items",items));
        }
        JSONArray contracts=new JSONArray(),clients=new JSONArray(),types=new JSONArray(); java.util.Set<String> families=new java.util.HashSet<>();
        for(Contract one:store.contracts()) contracts.put(new JSONObject().put("id",one.id).put("latest",families.add(one.family)).put("work",one.title()).put("client",one.get("client")).put("clientId",one.clientId).put("label",one.label()).put("code",one.code).put("number",one.get("number")).put("version",one.version)
            .put("type",Contract.type(one.type)[1]).put("status",one.status).put("date",BillPdf.day(one.date)).put("total",one.total()==null?"":Cobit.money(one.total().amount)));
        for(Client one:store.clients()) clients.put(new JSONObject().put("id",one.id).put("fields",new JSONObject(one.fields)));
        for(String[] type:Contract.TYPES) types.put(new JSONObject().put("type",type[0]).put("name",type[1]));
        JSONArray sheets=new JSONArray(); for(Materials.Sheet one:store.sheets()) sheets.put(sheet(one));
        JSONArray reach=new JSONArray(); for(String[] field:Client.FIELDS) reach.put(new JSONObject().put("field",field[0]).put("label",field[1]));
        JSONArray trades=new JSONArray(); java.util.List<Trades.Trade> chosen=store.chosenTrades(); for(Trades.Trade one:store.trades.all.values()) trades.put(new JSONObject().put("id",one.id).put("name",one.list.name).put("on",chosen.contains(one)));
        JSONArray profile=new JSONArray(); Map<String,String> filled=store.profile();
        for(String[] field:Cobit.PROFILE) profile.put(new JSONObject().put("field",field[0]).put("label",field[1]).put("value",filled.get(field[0])));
        JSONArray kinds=new JSONArray(); for(String[] kind:Cobit.KINDS) if(!kind[0].equals(Cobit.ESTIMATE)) kinds.put(new JSONObject().put("kind",kind[0]).put("name",kind[1]));
        JSONObject statuses=new JSONObject(); for(String[] status:Cobit.STATUSES) statuses.put(status[0],status[1]);
        return new JSONObject().put("version",CobitBrand.version(context)).put("developer",Maker.NAME).put("mail",Maker.MAIL).put("site",CobitBrand.SITE).put("kinds",kinds).put("statuses",statuses).put("terms",String.join("\n",store.terms())).put("logo",store.logoVersion()).put("change",change).put("imperial",store.imperial()).put("daily",DailyBackup.on(context)).put("phoneCopy",DailyBackup.about(context,false)).put("phoneWrong",DailyBackup.wrong(context,false)).put("driveCopy",DailyBackup.about(context,true)).put("driveWrong",DailyBackup.wrong(context,true)).put("contracts",contracts).put("clients",clients).put("types",types).put("clientFields",reach).put("levels",new JSONArray(java.util.Arrays.asList(Contract.LEVELS))).put("books",books).put("lists",lists).put("units",new JSONArray(Cobit.UNITS.keySet())).put("profile",profile).put("trades",trades).put("tradeNote",Trades.NOTE).put("sheets",sheets);
    }

    /** The materials of every trade with their usual sizes, grades and makes, which stay the same while the app runs. */
    private JSONObject materials() throws JSONException {
        JSONArray trades=new JSONArray();
        for(Materials.Trade trade:store.materials.trades.values()) {
            JSONArray kinds=new JSONArray();
            for(Materials.Kind one:trade.kinds) { JSONObject specs=new JSONObject(); for(Map.Entry<String,java.util.List<String>> spec:one.specs.entrySet()) specs.put(spec.getKey(),new JSONArray(spec.getValue()));
                kinds.put(new JSONObject().put("key",one.key).put("name",one.name).put("unit",one.unit).put("standard",one.standard).put("specs",specs).put("makes",new JSONArray(one.makes))); }
            trades.put(new JSONObject().put("id",trade.id).put("name",trade.name).put("kinds",kinds));
        }
        return new JSONObject().put("trades",trades);
    }
    private static JSONObject sheet(Materials.Sheet sheet) throws JSONException {
        JSONArray lines=new JSONArray();
        for(Materials.Line one:sheet.lines) { JSONArray specs=new JSONArray(); for(Map.Entry<String,String> spec:one.specs.entrySet()) specs.put(new JSONArray().put(spec.getKey()).put(spec.getValue()));
            lines.put(new JSONObject().put("key",one.id).put("kind",one.kind).put("name",one.name).put("unit",one.unit).put("about",one.about()).put("standard",one.standard).put("make",one.make).put("model",one.model).put("note",one.note).put("quantity",Materials.figure(one.quantity)).put("specs",specs)); }
        return new JSONObject().put("id",sheet.id).put("label",sheet.label()).put("trade",sheet.trade).put("work",sheet.work).put("client",sheet.client).put("clientId",sheet.clientId).put("number",sheet.number).put("date",sheet.date).put("day",BillPdf.day(sheet.date)).put("file",BillPdf.fileName(sheet)).put("lines",lines);
    }
    /** How an item is measured: the names of its sizes, which are fixed, and the ways to choose from. */
    private static JSONObject shape(JSONObject into,Cobit.Item item,boolean imperial) throws JSONException {
        JSONArray names=new JSONArray(),fixed=new JSONArray(),forms=new JSONArray(); String[] has=item.shape.names(item.unit,item.name);
        for(int i=0;i<3;i++) { names.put(has[i]==null?"":has[i]); fixed.put(has[i]==null?"":Cobit.length(item,i+2,item.shape.fixed[i],imperial)); }
        for(int form:Shape.choices(item.unit)) forms.put(new JSONArray(java.util.Arrays.asList(Shape.FORMS[form])));
        return into.put("names",names).put("fixed",fixed).put("forms",forms).put("form",item.shape.form).put("sizes",item.shape.about(item.unit,item.name,imperial));
    }

    private JSONObject contract(Contract contract) throws JSONException {
        JSONArray fields=new JSONArray(),lines=new JSONArray(),materials=new JSONArray(),clauses=new JSONArray(),versions=new JSONArray();
        for(String[] field:Contract.FIELDS) fields.put(new JSONObject().put("field",field[0]).put("label",field[1]).put("value",contract.get(field[0])));
        for(Contract.Line line:contract.lines) lines.put(new JSONObject().put("key",line.item.key).put("name",line.item.name).put("unit",Cobit.unit(line.item).name).put("rate",line.item.rate==null?"":Cobit.money(line.item.rate))
            .put("quantity",line.quantity==null?"":Cobit.figure(line.quantity,Cobit.unit(line.item))).put("amount",line.amount()==null?"":Cobit.money(line.amount())));
        for(Contract.Material one:contract.materials) materials.put(new JSONObject().put("key",one.id).put("name",one.name).put("grade",one.grade).put("byClient",one.byClient));
        for(Contract.Clause one:contract.clauses) clauses.put(new JSONObject().put("key",one.id).put("title",one.title).put("text",one.text));
        for(Contract one:store.versions(contract.family)) versions.put(new JSONObject().put("id",one.id).put("version",one.version).put("status",one.status));
        java.util.List<String> changes=store.changes(contract); Cobit.Total total=contract.total();
        return new JSONObject().put("id",contract.id).put("title",contract.title()).put("code",contract.code).put("label",contract.label()).put("type",Contract.type(contract.type)[1]).put("version",contract.version).put("status",contract.status).put("date",contract.date).put("from",contract.from)
            .put("fields",fields).put("lines",lines).put("materials",materials).put("clauses",clauses).put("versions",versions).put("changes",changes==null?"":String.join(", ",changes).toLowerCase(Locale.ROOT)).put("discount",Cobit.percent(contract.discount)).put("gross",total==null?"":Cobit.money(total.gross)).put("less",total==null?"":Cobit.money(total.less)).put("total",total==null?"":Cobit.money(total.amount)).put("file",BillPdf.fileName(contract));
    }

    private JSONObject book(Cobit.Book book) throws JSONException {
        JSONArray entries=new JSONArray();
        for(Cobit.Entry entry:book.entries) {
            Cobit.Unit unit=Cobit.unit(entry.item); Cobit.Sum sum=Cobit.sum(entry);
            JSONArray rows=new JSONArray();
            for(Cobit.Row row:entry.rows) {
                String quantity="",problem="";
                try { BigDecimal value=Cobit.quantity(row.cells,unit); if(value!=null) quantity=Cobit.figure(value,unit); }
                catch(IllegalArgumentException | ArithmeticException error) { problem=Cobit.needs(unit); }
                JSONArray cells=new JSONArray().put(row.cells[0]).put(row.cells[1]);
                for(int i=2;i<5;i++) cells.put(Cobit.length(entry.item,i,row.cells[i],book.imperial));
                boolean[] asked=entry.item.shape.asked(entry.item.unit,entry.item.name,row.cells); JSONArray open=new JSONArray(); for(int i=0;i<3;i++) open.put(asked[i]);
                Mark mark=row.mark; if(mark.gone()) quantity="";
                rows.put(new JSONObject().put("asked",open).put("change",mark.change).put("sealed",mark.seal!=null && !Cobit.correction(book)).put("site",mark.seal==null?"":mark.seal.about())
                    .put("was",mark.was==null?"":(mark.was[0].equals(row.cells[0]) || mark.was[0].isEmpty()?"":mark.was[0]+", ")+Cobit.sizes(entry.item,mark.was,book.imperial,false)+(mark.wasSeal==null?"":", on site "+mark.wasSeal.about()))
                    .put("billed",Cobit.grown(entry.item,row.cells) && !mark.gone()?Cobit.sizes(entry.item,row.cells,book.imperial,true):"").put("id",row.id).put("cells",cells).put("quantity",quantity).put("problem",problem));
            }
            entries.put(shape(new JSONObject(),entry.item,book.imperial).put("round",unit.round==null?0:entry.item.round).put("rounds",unit.dimensions>0 && !unit.steel).put("key",entry.item.key).put("name",entry.item.name).put("unit",unit.name).put("rate",entry.item.rate==null?"":Cobit.money(entry.item.rate))
                .put("quantity",sum.wrong>0?"":Cobit.figure(sum.quantity,unit)).put("less",Cobit.lessBefore(entry)).put("under",entry.clash || sum.less && sum.quantity.signum()<0).put("amount",sum.amount==null?"":Cobit.money(sum.amount)).put("rows",rows));
        }
        Cobit.Total total=Cobit.total(book);
        return new JSONObject().put("of",book.of).put("correction",Cobit.correction(book)).put("changes",Cobit.changed(book)).put("sealed",Cobit.sealed(book)).put("id",book.id).put("work",book.work).put("client",book.client).put("number",book.number).put("label",Cobit.label(book)).put("kind",book.kind).put("estimate",Cobit.estimate(book)).put("status",book.status).put("from",book.from).put("year",Cobit.year(book.date)).put("date",book.date)
            .put("imperial",book.imperial).put("rates",book.rates).put("list",book.list).put("file",BillPdf.fileName(book)).put("entries",entries).put("discount",Cobit.percent(book)).put("gross",Cobit.money(total.gross)).put("less",Cobit.money(total.less)).put("total",Cobit.money(total.amount)).put("open",total.open)
            .put("follows",Cobit.follows(book)).put("net",book.net).put("earlier",String.join(", ",book.earlier)).put("waiting",String.join(", ",book.waiting)).put("shrunk",Cobit.locked(book)?"":Cobit.shrunk(book));
    }

    private static String text(JSONObject from,String name,int most) throws JSONException {
        String text=from.getString(name).replaceAll("\\p{Cntrl}+"," ").trim();
        if(text.length()>most) throw new IllegalArgumentException("Too long");
        return text;
    }
    private static void kept(boolean there) throws Refused { if(!there) throw new Refused(404,"It is no longer there"); }

    private JSONObject act(JSONObject ask) throws JSONException, Refused {
        String id=ask.optString("id"),key=ask.optString("key"),row=ask.optString("row");
        JSONObject answer=new JSONObject();
        switch(ask.getString("act")) {
            case "newBook": answer.put("id",store.addBook(ask.optBoolean("estimate")).id); break;
            case "status": kept(store.setStatus(id,ask.getString("value"))); break;
            case "convert": answer.put("id",found(store.convert(id,ask.getString("kind"),ask.getBoolean("measures"))).id); break;
            case "client": {
                JSONObject typed=ask.getJSONObject("fields"); Map<String,String> fields=new HashMap<>();
                for(String[] field:Client.FIELDS) if(typed.has(field[0])) fields.put(field[0],text(typed,field[0],300));
                if((id.isEmpty() || fields.containsKey("name")) && fields.getOrDefault("name","").isEmpty()) throw new Refused(422,"A client needs a name");
                String same=store.clientId(fields.getOrDefault("name",""));
                if(!same.isEmpty() && !same.equals(id)) throw new Refused(422,"That client is in the list already");
                answer.put("id",found(store.saveClient(id,fields))); break;
            }
            case "deleteClient": store.deleteClient(id); break;
            case "newContract": answer.put("id",store.addContract(ask.getString("type"),ask.optString("estimate")).id); break;
            case "contractStatus": kept(store.setContractStatus(id,ask.getString("value"))); break;
            case "nextVersion": answer.put("id",found(store.nextVersion(id)).id); break;
            case "deleteContract": store.deleteContract(id); break;
            case "contractField": {
                String field=ask.getString("field"),value=text(ask,"value",300);
                if(field.equals("date")) { try { java.time.LocalDate.parse(value); } catch(RuntimeException bad) { throw new Refused(422,"Choose a date"); } kept(store.editContract(id,one->one.date=value)); break; }
                if(field.equals("discount")) { BigDecimal off=Cobit.percent(value); kept(store.editContract(id,one->one.discount=off)); break; }
                boolean known=false; for(String[] one:Contract.FIELDS) known|=one[0].equals(field);
                if(!known) throw new Refused(400,"Bad request");
                kept(store.editContract(id,one->one.fields.put(field,value))); break;
            }
            case "contractRates": { Cobit.ItemList list=found(store.list(ask.getString("list"))); kept(store.editContract(id,one->one.take(list))); answer.put("title",list.title()); break; }
            case "contractLine": {
                Contract.Line line=key.isEmpty()?null:found(store.contract(id)).line(key); Cobit.Item item=item(ask,key,line==null?null:line.item); BigDecimal quantity=Contract.quantity(text(ask,"quantity",20));
                boolean[] there={true};
                kept(store.editContract(id,one->{ Contract.Line now=one.line(item.key); if(now!=null) { now.item=item; now.quantity=quantity; } else if(key.isEmpty()) one.lines.add(new Contract.Line(item,quantity)); else there[0]=false; }));
                kept(there[0]); answer.put("key",item.key); break;
            }
            case "deleteLine": kept(store.editContract(id,one->one.lines.removeIf(line->line.item.key.equals(key)))); break;
            case "material": {
                String name=text(ask,"name",200),grade=text(ask,"grade",300),made=key.isEmpty()?CobitStore.id():key; boolean byClient=ask.getBoolean("byClient"); boolean[] there={key.isEmpty()};
                kept(store.editContract(id,one->{
                    for(Contract.Material now:one.materials) if(now.id.equals(made)) { now.name=name; now.grade=grade; now.byClient=byClient; there[0]=true; }
                    if(key.isEmpty()) one.materials.add(new Contract.Material(made,name,grade,byClient));
                }));
                kept(there[0]); answer.put("key",made); break;
            }
            case "deleteMaterial": kept(store.editContract(id,one->one.materials.removeIf(now->now.id.equals(key)))); break;
            case "clause": {
                String title=text(ask,"title",200),words=text(ask,"text",3000),made=key.isEmpty()?CobitStore.id():key; boolean[] there={key.isEmpty()};
                kept(store.editContract(id,one->{
                    for(Contract.Clause now:one.clauses) if(now.id.equals(made)) { now.title=title; now.text=words; there[0]=true; }
                    if(key.isEmpty()) one.clauses.add(new Contract.Clause(made,title,words));
                }));
                kept(there[0]); answer.put("key",made); break;
            }
            case "deleteClause": kept(store.editContract(id,one->one.clauses.removeIf(now->now.id.equals(key)))); break;
            case "checkBackup": case "restore": {
                CobitBackup backup; String file=ask.getString("file");
                if(Crypt.locked(file)) {
                    String typed=ask.optString("password");
                    try { file=Crypt.unlock(typed.isEmpty()?BackupPassword.of(context):typed,file); } catch(java.security.GeneralSecurityException wrong) { throw new Refused(423,typed.isEmpty()?"This backup has a password":"That is not its password, or the file is damaged"); }
                }
                try { backup=new CobitBackup(file); } catch(IOException bad) { throw new Refused(422,"That is not a COBIT backup"); }
                if(ask.getString("act").equals("checkBackup")) { answer.put("contents",backup.contents()).put("made",backup.made); break; }
                if(android.os.Build.VERSION.SDK_INT<29) throw new Refused(422,"Restoring needs Android 10");
                try { answer.put("copy",backup.restore(context,store)); } catch(IOException bad) { Log.w("Cobit","Could not restore",bad); throw new Refused(500,"The phone could not restore it. Nothing was changed."); }
                break;
            }
            case "checkMeasured": case "measured": {
                SiteFile file; try { file=SiteFile.read(ask.getString("file")); } catch(IOException bad) { throw new Refused(422,bad.getMessage()); }
                if(ask.getString("act").equals("measured")) { answer.put("id",store.receive(file).id); break; }
                CobitStore.Arrival here=store.arrival(file); Cobit.Total total=Cobit.total(here.bill);
                answer.put("code",here.contract.code).put("title",here.contract.title()).put("client",here.bill.client).put("rates",here.contract.label()).put("name",file.name).put("rows",file.rows.size()).put("items",here.bill.entries.size())
                    .put("total",Cobit.money(total.amount)).put("open",total.open).put("before",here.before==null?"":Cobit.label(here.before)).put("note",SiteNotes.of(file,here,total)); break;
            }
            case "terms": {
                String[] lines=ask.getString("value").split("\n"); java.util.List<String> terms=new java.util.ArrayList<>();
                for(String line:lines) { String term=line.replaceAll("\\p{Cntrl}+"," ").trim(); if(term.length()>500 || terms.size()>=40) throw new IllegalArgumentException("Too long"); terms.add(term); }
                store.setTerms(terms); break;
            }
            case "quotation": {
                String client=text(ask,"client",200),work=text(ask,"work",200),number=text(ask,"number",40);
                kept(store.editList(id,list->{ list.client=client; list.work=work; list.number=number; })); answer.put("file",BillPdf.fileName(found(store.list(id)))); break;
            }
            case "deleteBook": store.deleteBook(id); break;
            case "bookField": {
                String field=ask.getString("field"),value=text(ask,"value",200);
                if(field.equals("date")) try { java.time.LocalDate.parse(value); } catch(RuntimeException bad) { throw new Refused(422,"Choose a date"); }
                kept(store.editBook(id,book->set(book,field,value))); break;
            }
            case "profile": {
                String field=ask.getString("field"),value=text(ask,"value",300); boolean known=false;
                for(String[] one:Cobit.PROFILE) known|=one[0].equals(field);
                if(!known) throw new Refused(400,"Bad request");
                store.editProfile(profile->profile.put(field,value)); break;
            }
            case "trade": found(store.trades.all.get(id)); store.setTrade(id,ask.getBoolean("value")); break;
            case "logo": {
                String file=ask.getString("file"); byte[] logo=null;
                if(!file.isEmpty()) try { logo=CobitLogo.prepare(android.util.Base64.decode(file,android.util.Base64.DEFAULT)); }
                catch(IOException | IllegalArgumentException bad) { throw new Refused(422,"That picture cannot be read"); }
                store.setLogo(logo); break;
            }
            case "units": store.setImperial(ask.getBoolean("imperial")); break;
            case "daily": DailyBackup.turn(context,ask.getBoolean("value")); break;
            case "apply": {
                Cobit.ItemList list=found(store.list(ask.getString("list")));
                int[] missing={0};
                kept(store.editBook(id,book->missing[0]=Cobit.apply(book,list)));
                answer.put("missing",missing[0]).put("title",list.title()); break;
            }
            case "addEntry": {
                Cobit.ItemList list=found(store.list(ask.getString("list"))); Cobit.Item item=found(list.item(key));
                kept(store.editBook(id,book->CobitView.add(book,list,item))); break;
            }
            case "deleteEntry": kept(store.editBook(id,book->Cobit.remove(book,key))); break;
            case "row": {
                JSONArray cells=ask.getJSONArray("cells"); String[] typed=new String[5];
                for(int i=0;i<5;i++) typed[i]=cells.getString(i).replaceAll("\\p{Cntrl}+"," ");
                if(typed[0].length()>300) throw new IllegalArgumentException("Too long");
                boolean[] there={false}; String made=row.isEmpty()?CobitStore.id():row;
                kept(store.editBook(id,book->{
                    Cobit.Entry entry=book.entry(key); if(entry==null) return; boolean inches=ask.optBoolean("imperial",book.imperial);
                    Cobit.Row old=entry.row(made);
                    if(old==null && !row.isEmpty()) return;
                    // A PC is not on the site, so nothing typed on it is tagged.
                    Cobit.measure(book,entry,made,Cobit.typed(old==null?null:old.cells,inches,typed,entry.item),null,false);
                    there[0]=true;
                }));
                kept(there[0]); answer.put("row",made); break;
            }
            case "deleteRow": kept(store.editBook(id,book->{ Cobit.Entry entry=book.entry(key); if(entry!=null) Cobit.unmeasure(book,entry,row); })); break;
            case "newList": answer.put("id",store.addList().id); break;
            case "listName": { String name=text(ask,"value",100); kept(store.editList(id,list->list.name=name)); break; }
            case "duplicateList": answer.put("id",found(store.duplicate(id)).id); break;
            case "deleteList": store.deleteList(id); break;
            case "shape": {
                String form=ask.getString("form"); JSONArray sizes=ask.getJSONArray("fixed"); boolean imperial=ask.getBoolean("imperial"); boolean[] there={false};
                kept(store.editList(id,list->{
                    Cobit.Item item=list.item(key); if(item==null) return; there[0]=true; boolean can=false; for(int one:Shape.choices(item.unit)) can|=Shape.FORMS[one][0].equals(form); if(!can) throw new IllegalArgumentException("Not for this unit");
                    item.shape.form=form; String[] names=item.shape.names(item.unit,item.name);
                    for(int i=0;i<3;i++) { BigDecimal size=names[i]==null?null:item.shape.read(item.unit,item.name,i+2,sizes.optString(i).trim(),imperial); item.shape.fixed[i]=size==null || size.signum()<=0?"":size.stripTrailingZeros().toPlainString(); }
                })); kept(there[0]); break;
            }
            case "round": {
                int step=ask.getInt("value"); boolean known=false; for(int one:Cobit.ROUNDS) known|=one==step; if(!known) throw new Refused(400,"Bad request");
                kept(store.editBook(id,book->{ for(Cobit.Entry entry:book.entries) { Cobit.Unit unit=Cobit.unit(entry.item); if((key.isEmpty() || entry.item.key.equals(key)) && unit.dimensions>0 && !unit.steel) entry.item.round=step; } })); break;
            }
            case "correct": answer.put("id",found(store.correct(id)).id); break;
            case "unseal": kept(store.editBook(id,book->{ Cobit.Entry entry=book.entry(key); if(entry!=null) Cobit.unseal(entry,row); })); break;
            case "putBack": kept(store.editBook(id,book->{ Cobit.Entry entry=book.entry(key); if(entry!=null && entry.row(row)!=null && entry.row(row).mark.gone()) entry.row(row).mark.back(); })); break;
            case "newSheet": { String from=ask.optString("contract"); answer.put("id",store.addSheet(from.isEmpty()?null:found(store.contract(from))).id); break; }
            case "sheetField": {
                String field=ask.getString("field"),value=text(ask,"value",200); if(field.equals("date")) try { java.time.LocalDate.parse(value); } catch(RuntimeException bad) { throw new Refused(422,"Choose a date"); }
                if(!field.matches("work|client|number|date")) throw new Refused(400,"Bad request");
                kept(store.editSheet(id,sheet->{ if(field.equals("work")) sheet.work=value; else if(field.equals("client")) sheet.client=value; else if(field.equals("number")) sheet.number=value; else sheet.date=value; })); break;
            }
            case "sheetAdd": {
                JSONArray keys=ask.getJSONArray("keys"); Materials.Trade trade=found(store.materials.trades.get(ask.getString("trade"))); java.util.List<Materials.Line> lines=new java.util.ArrayList<>();
                for(int i=0;i<keys.length();i++) lines.add(found(store.materials.line(CobitStore.id(),keys.getString(i))));
                kept(store.editSheet(id,sheet->{ sheet.lines.addAll(lines); if(!lines.isEmpty() && !sheet.trade.contains(trade.name)) sheet.trade+=(sheet.trade.isEmpty()?"":", ")+trade.name; })); break;
            }
            case "sheetAgain": kept(store.editSheet(id,sheet->{ Materials.Line now=sheet.line(key); if(now!=null) sheet.lines.add(sheet.lines.indexOf(now)+1,Materials.again(CobitStore.id(),now)); })); break;
            case "sheetLine": {
                String name=text(ask,"name",200),unit=text(ask,"unit",20),make=text(ask,"make",100),model=text(ask,"model",200),remarks=text(ask,"note",300),made=key.isEmpty()?CobitStore.id():key; BigDecimal quantity=Contract.quantity(text(ask,"quantity",20)); JSONArray specs=ask.optJSONArray("specs"); boolean[] there={false};
                if(name.isEmpty()) throw new Refused(422,"A material needs a name");
                Map<String,String> sizes=new java.util.LinkedHashMap<>(); if(specs!=null) { if(specs.length()>12) throw new IllegalArgumentException("Too long"); for(int i=0;i<specs.length();i++) { String of=specs.getJSONArray(i).getString(0),value=specs.getJSONArray(i).getString(1).replaceAll("\\p{Cntrl}+"," ").trim(); if(of.length()>60 || value.length()>200) throw new IllegalArgumentException("Too long"); sizes.put(of,value); } }
                kept(store.editSheet(id,sheet->{
                    Materials.Line now=sheet.line(made); if(now==null) { if(!key.isEmpty()) return; now=new Materials.Line(made,""); sheet.lines.add(now); }
                    now.name=name; now.unit=unit.isEmpty()?"Nos":unit; now.make=make; now.model=model; now.note=remarks; now.quantity=quantity; if(specs!=null) { now.specs.clear(); now.specs.putAll(sizes); } there[0]=true;
                })); kept(there[0]); answer.put("key",made); break;
            }
            case "deleteSheetLine": kept(store.editSheet(id,sheet->sheet.lines.removeIf(one->one.id.equals(key)))); break;
            case "deleteSheet": store.deleteSheet(id); break;
            case "item": {
                Cobit.ItemList of=store.list(id); Cobit.Item item=item(ask,key,of==null || key.isEmpty()?null:of.item(key));
                kept(store.editList(id,list->CobitView.put(list,item))); answer.put("key",item.key); break;
            }
            case "deleteItem": kept(store.editList(id,list->list.items.removeIf(item->item.key.equals(key)))); break;
            default: throw new Refused(400,"Bad request");
        }
        return answer;
    }

    /** An item as typed. How it is measured stays, until its unit is another one. */
    private static Cobit.Item item(JSONObject ask,String key,Cobit.Item old) throws JSONException {
        Cobit.Item item=old==null?new Cobit.Item(key.isEmpty()?CobitStore.id():key):old.copy(); String unit=Cobit.unit(ask.getString("unit")).name; boolean other=old==null || !old.unit.equals(unit);
        item.name=text(ask,"name",300); item.unit=unit; item.rate=Cobit.rate(text(ask,"rate",20)); if(other) { item.shape=new Shape(); item.shape.fromName(unit,item.name); } return item;
    }
    private static void set(Cobit.Book book,String field,String value) {
        switch(field) {
            case "work": book.work=value; break;
            case "client": book.client=value; break;
            case "number": book.number=value; break;
            case "kind": if(Cobit.estimate(book) || value.equals(Cobit.ESTIMATE)) throw new IllegalArgumentException("Not a bill"); book.kind=Cobit.kind(value)[0]; break;
            case "discount": book.discount=Cobit.percent(value); break;
            case "date": book.date=value; break;
            case "net": book.net=value.equals("yes"); break;
            default: throw new IllegalArgumentException("No such field");
        }
    }
}

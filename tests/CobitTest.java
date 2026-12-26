package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class CobitTest {
    private static void is(Object want,Object got) { if(!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError("expected "+want+" but got "+got); }
    private static String[] feet(String... typed) { return Cobit.typed(null,true,typed); }
    private static Cobit.Entry entry(String unit,String rate,String[]... rows) {
        Cobit.Item item=new Cobit.Item(unit); item.unit=unit; item.rate=Cobit.rate(rate);
        Cobit.Entry entry=new Cobit.Entry(item);
        for(String[] row:rows) entry.rows.add(new Cobit.Row("r"+entry.rows.size(),row));
        return entry;
    }
    private static void refused(Runnable task) { try { task.run(); } catch(IllegalArgumentException | ArithmeticException expected) { return; } throw new AssertionError("Was accepted"); }

    private static Client client() { Client one=new Client("c",0); one.fields.put("address","Road"); one.fields.put("registration","29X"); return one; }
    private static Trades trades() { try { return new Trades(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("assets/items.txt")),"UTF-8")); } catch(java.io.IOException error) { throw new IllegalStateException(error); } }
    private static Contract contract(String id,String family,int version,String code,String... items) {
        Contract one=new Contract(id,family,version,version); one.code=code; one.date="2026-12-24"; one.status="final"; one.fields.put("number","1"); one.fields.put("work","House"); one.fields.put("client","Client");
        for(String key:items) { Cobit.Item item=new Cobit.Item(key); item.name=key; item.unit="sq ft"; item.rate=new BigDecimal(10*version).setScale(2); one.lines.add(new Contract.Line(item,null)); }
        return one;
    }
    private static SiteFile measured(Contract of,String code,String... keys) {
        SiteFile file=SiteBill.rates(of,"Me",1); file.sheet="s1"; file.code=code; int n=0; for(String key:keys) file.rows.add(new SiteFile.Row(key,"r"+n++,feet("Wall","2","10","10","")));
        return file;
    }
    private static void no(String part,Runnable task) { try { task.run(); } catch(SiteBill.No why) { if(!why.getMessage().contains(part)) throw new AssertionError(why.getMessage()); return; } throw new AssertionError("Was accepted: "+part); }
    /** Measurements from the site find their contract, and only that. */
    private static void site() {
        Contract one=contract("c1","f",1,"P26001","wall","floor"),two=contract("c2","f",2,"P26001","wall","floor"),other=contract("d1","g",1,"P26002","wall"); List<Contract> mine=Arrays.asList(two,one,other);
        SiteFile file=measured(one," p26 001","floor","wall","wall");
        is("c1",SiteBill.contract(file,mine).id); is("c2",SiteBill.newer(one,mine).id); is(null,SiteBill.newer(two,mine));
        Cobit.Book bill=new Cobit.Book("b",0); SiteBill.fill(bill,one,file);
        is("wall floor",bill.entries.get(0).item.key+" "+bill.entries.get(1).item.key); is("House/Client/P26001",bill.work+"/"+bill.client+"/"+bill.from);
        // 2 x 10 ft x 10 ft, three times, at the contract's 10 and not at any rate in the file.
        file.items.set(0,new SiteFile.Item("wall","wall","sq ft","999.00",new Shape())); SiteBill.measure(bill,one,file); is("6000.00",Cobit.total(bill).amount);
        no("another contractor",()->SiteBill.contract(measured(contract("x","z",1,"P26001","wall"),"P26001","wall"),mine));
        no("no project here",()->SiteBill.contract(measured(contract("x","z",1,"P26009","wall"),"P26009","wall"),mine));
        no("not that of this project",()->SiteBill.contract(measured(one,"P26002","wall"),mine));
        no("no measurements",()->SiteBill.contract(measured(one,"P26001"),mine)); no("without measurements",()->SiteBill.contract(SiteBill.rates(one,"Me",1),mine));
        SiteFile more=measured(contract("c1","f",1,"P26001","wall","gate"),"P26001","gate"); no("does not match",()->SiteBill.contract(more,mine));
        is("c2",SiteBill.contract(file,Arrays.asList(two,other)).id);
        one.status="draft"; no("no longer finalised",()->SiteBill.contract(file,mine)); no("Finalise",()->SiteBill.rates(one,"Me",1)); one.status="final"; one.lines.get(0).item.rate=null; no("no rate",()->SiteBill.rates(one,"Me",1));
        is("P26003",SiteBill.code("2027-03-31",mine)); is("P27001",SiteBill.code("2027-04-01",mine)); is("P26001",SiteBill.code("2026-05-01",new ArrayList<>()));
    }
    private static String[] row(String... cells) { return cells; }
    private static String read(String name) { try { return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(name)),"UTF-8"); } catch(java.io.IOException error) { throw new IllegalStateException(error); } }
    private static void sealed(String want,Runnable task) { try { task.run(); } catch(Cobit.Sealed no) { if(no.getMessage().contains(want)) return; throw no; } throw new AssertionError("Was accepted"); }
    private static void extras() {
        // A calculation typed on the PC, with its own signs.
        is("[Wall [Length = 2+3+(4×3)−6], , 11.00, 3.00, ]",Arrays.toString(Cobit.typed(null,false,new String[]{"Wall","","2+3+(4*3)-6","3",""})));
        // Rounding up for billing: lengths go up, thicknesses, fixed sizes and whole steps stay.
        Cobit.Entry brick=entry("cu ft","280",feet("Wall","1","10'1\"","9\"","9'")); is("68.06",Cobit.sum(brick).quantity); brick.item.round=6; is("70.88",Cobit.sum(brick).quantity);
        brick.item.round=3; is("69.19",Cobit.sum(brick).quantity); is(true,Cobit.grown(brick.item,brick.rows.get(0).cells)); brick.item.shape.fixed[0]=brick.rows.get(0).cells[2]; is("68.06",Cobit.sum(brick).quantity); brick.item.shape.fixed[0]=""; brick.item.metric=true; is("68.06",Cobit.sum(brick).quantity);
        Cobit.Entry exact=entry("sq ft","1",feet("","","10","9","")); exact.item.round=12; is("90.00",Cobit.sum(exact).quantity); exact.item.round=9; is("94.50",Cobit.sum(exact).quantity);
        // Steel by length and dia: 100 m of 12 mm at d²/162. Finalised with three decimals it keeps them.
        Cobit.Item bar=new Cobit.Item("s"); bar.name="TMT steel"; bar.unit="kg"; is("88.89",Cobit.quantity(Cobit.typed(null,false,row("","1","100","12",""),bar),Cobit.unit(bar))); bar.unit="MT"; is("0.09",Cobit.quantity(row("","1","100","0.012",""),Cobit.unit(bar))); bar.exact=true; is("0.089",Cobit.quantity(row("","1","100","0.012",""),Cobit.unit(bar)));
        // What was taken on site stays in an original, and a correction copy shows what became of it.
        Cobit.Book bill=new Cobit.Book("o",0); bill.number="4"; Cobit.Entry wall=entry("sq ft","10",feet("A","1","10","10",""),feet("B","1","5","10","")); bill.entries.add(wall); Cobit.Row a=wall.rows.get(0);
        a.mark.seal=Seal.read("o/r0|15.268911,76.387122|8|1798089120000|k|s"); Seal seal=a.mark.seal; String[] more=feet("A","1","12","10",""),name=feet("Hall","1","10","10","");
        sealed("on site",()->Cobit.measure(bill,wall,"r0",more,null,false)); sealed("on site",()->Cobit.unmeasure(bill,wall,"r0")); sealed("on site",()->Cobit.remove(bill,"sq ft")); Cobit.measure(bill,wall,"r0",name,null,false); is(seal,a.mark.seal); is("1500.00",Cobit.total(bill).amount);
        Cobit.Book copy=new Cobit.Book("c",0); Cobit.correct(bill,copy,1); is("4-C1",copy.number); is("RA Bill 4",copy.of); is(0,Cobit.changed(copy)); is(1,Cobit.sealed(copy)); Cobit.Entry now=copy.entries.get(0);
        Cobit.measure(copy,now,"r0",more,null,false); Cobit.unmeasure(copy,now,"r1"); Cobit.measure(copy,now,"r2",feet("C","1","1","1",""),null,false); is(3,Cobit.changed(copy)); is("1210.00",Cobit.total(copy).amount); is("1500.00",Cobit.total(bill).amount); is("Hall",now.rows.get(0).mark.was[0]);
        sealed("taken out",()->Cobit.measure(copy,now,"r1",more,null,false)); Cobit.unmeasure(copy,now,"r2"); is(2,now.rows.size()); now.row("r1").mark.back(); is("1700.00",Cobit.total(copy).amount);
        Cobit.unseal(wall,"r0"); Cobit.measure(bill,wall,"r0",more,null,false); is("1700.00",Cobit.total(bill).amount); Cobit.remove(copy,"sq ft"); is(1,copy.entries.size()); is("0.00",Cobit.total(copy).amount);
        // Materials: every trade has some, and a list line starts with their specifications.
        Materials all=new Materials(read("assets/materials.txt")); is(8,all.trades.size()); for(Materials.Trade trade:all.trades.values()) is(true,trade.kinds.size()>=8);
        Materials.Line tmt=all.line("x","tmt"); is("[Dia, Grade]",tmt.specs.keySet()); is(true,all.options(tmt,"Dia").contains("12 mm")); is(true,all.options(tmt,"Make").size()>3); tmt.specs.put("Dia","12 mm"); tmt.quantity=new BigDecimal("1200.00"); is("Dia 12 mm, IS 1786",tmt.about()); is("1,200",Materials.figure(tmt.quantity)); is("",Materials.again("y",tmt).model);
        is("1,000 L",all.options(all.line("x","tank"),"Capacity").get(1)); is("Bag 50 kg, IS 1489 (Part 1)",all.line("x","cement-ppc").about()); refused(()->new Materials("= a | A\nk | M | kg | | |\nk | M | kg | | |"));
    }
    public static void main(String[] args) {
        site();
        // Two walls less a door, in feet.
        Cobit.Entry wall=entry("sq ft","45.50",feet("Wall","2","10'6\"","9",""),feet("Door","-1","3","7",""));
        is("168.00",Cobit.sum(wall).quantity); is("7644.00",Cobit.sum(wall).amount);
        // The same wall billed by the square metre.
        wall.item.unit="sq m"; is("15.61",Cobit.sum(wall).quantity);
        is("1.00",Cobit.quantity(feet("Sand","","10","10","1"),Cobit.unit("brass")));
        is("0.90",Cobit.quantity(Cobit.typed(null,false,new String[]{"","3","2","1.5","0.1"}),Cobit.unit("cu m")));
        is("1.23",Cobit.quantity(feet("Steel","1.2345","","",""),Cobit.unit("MT")));
        is(null,Cobit.quantity(feet("Only words","","","",""),Cobit.unit("sq ft")));
        // Printed rows add up to the printed total.
        Cobit.Entry thirds=entry("sq m","1",Cobit.typed(null,false,new String[]{"","","0.333","1",""}),Cobit.typed(null,false,new String[]{"","","0.333","1",""}));
        is("0.66",Cobit.sum(thirds).quantity);

        // An area is not billed as a volume, nor anything without a rate; neither is quietly left out.
        Cobit.Entry wrong=entry("cu ft","10",feet("","1","10","10","")),unpriced=entry("Nos","",feet("","4","","",""));
        is(null,Cobit.sum(wrong).amount); is(1,Cobit.sum(wrong).wrong); is(null,Cobit.sum(unpriced).amount);
        Cobit.Book book=new Cobit.Book("b",0); wall.item.unit="sq ft"; book.entries.addAll(Arrays.asList(wall,wrong,unpriced));
        is("7644.00",Cobit.total(book).amount); is(2,Cobit.total(book).open);

        // Versions: numbers go on from the highest one, items keep their keys, copies are apart.
        Cobit.ItemList one=new Cobit.ItemList("1","f",1,0); one.name="House"; one.items.add(wall.item.copy());
        List<Cobit.ItemList> all=new ArrayList<>(Arrays.asList(one));
        Cobit.ItemList two=Cobit.duplicate(one,all,"2",0); all.add(two);
        Cobit.ItemList three=Cobit.duplicate(one,all,"3",0);
        is("House v2",two.title()); is(3,three.version); is("sq ft",two.items.get(0).key);
        two.items.get(0).rate=new BigDecimal("50.00");
        is("45.50",one.items.get(0).rate);
        is("7644.00",Cobit.sum(wall).amount);
        is(2,Cobit.apply(book,two)); is("8400.00",Cobit.sum(book.entries.get(0)).amount); is("House v2",book.rates);
        two.items.get(0).rate=new BigDecimal("99.00");
        is("8400.00",Cobit.sum(book.entries.get(0)).amount);

        is("12,34,567.00",Cobit.money(new BigDecimal("1234567"))); is("999.50",Cobit.money(new BigDecimal("999.5")));
        is("1,00,000.00",Cobit.money(new BigDecimal("99999.999"))); is("−1,234.00",Cobit.money(new BigDecimal("-1234"))); is("10,00,00,000.00",Cobit.money(new BigDecimal("100000000")));
        is("4",Cobit.figure(new BigDecimal("4.00"),Cobit.unit("Nos"))); is("100",Cobit.figure(new BigDecimal("100"),Cobit.unit("Nos"))); is("4.00",Cobit.figure(new BigDecimal("4"),Cobit.unit("sq ft")));
        is("1234.50",Cobit.rate("₹ 1,234.5")); is(null,Cobit.rate(" ")); refused(()->Cobit.rate("-5")); refused(()->Cobit.rate("1.234")); refused(()->Cobit.rate("abc"));

        // Typed on a PC: x and hyphens, and a length left alone stays exact.
        is(Measurement.length("10'6\"",true),new BigDecimal(feet("","","10'-6\"","","")[2]));
        is(Measurement.length("10'−6\"",true),new BigDecimal(feet("","","10' - 6\"","","")[2]));
        is("7.50",Cobit.typed(null,false,new String[]{"","","10-2.5","",""})[2]);
        is("6",Cobit.quantity(Cobit.typed(null,false,new String[]{"","2x3","","",""}),Cobit.unit("Nos")).stripTrailingZeros().toPlainString());
        String[] exact={"","","1.23456","",""};
        is("1.23456",Cobit.typed(exact,false,new String[]{"","","1.23","",""})[2]); is("1.23456",Cobit.typed(exact,true,new String[]{"","",Cobit.length("1.23456",true),"",""})[2]);
        refused(()->feet("","","ten","","")); refused(()->feet("","1/0","","",""));
        java.util.Map<String,String> profile=new java.util.HashMap<>();
        is("[]",Cobit.letterhead(profile).toString());
        profile.put("name","A"); profile.put("phone","98"); profile.put("registration","29X"); profile.put("address","Main road, Hospet"); profile.put("email","");
        is("[Main road, Hospet, 98, GSTIN / Reg. no. 29X]",Cobit.letterhead(profile).toString());
        profile.put("email","a@b"); is("98   ·   a@b",Cobit.letterhead(profile).get(1));
        // Bills go by their trade names; one stored before there were kinds is a running bill.
        Cobit.Book named=new Cobit.Book("n",0); named.number="3"; is("RA Bill 3",Cobit.label(named)); named.kind="final"; is("Final Bill 3",Cobit.label(named));
        is("Running Account Bill",Cobit.kind("")[1]); is("First and Final Bill",Cobit.kind("only")[1]);
        // Financial years run from April to March.
        is("2026–27",Cobit.year("2026-04-01")); is("2025–26",Cobit.year("2026-03-31")); is("2099–00",Cobit.year("2099-12-31")); is("",Cobit.year("soon"));
        // An estimate becomes a bill of its own.
        Cobit.Book estimate=new Cobit.Book("e",0),bill=new Cobit.Book("c",0); estimate.kind=Cobit.ESTIMATE; estimate.number="4"; estimate.work="Wall"; wall.item.rate=Cobit.rate("45.50"); estimate.entries.add(wall); estimate.discount=Cobit.percent("5 %");
        int[] made={0}; Cobit.convert(estimate,bill,true,()->"new"+(++made[0]));
        is("Estimate 4",bill.from); is("RA Bill",Cobit.label(bill)); is(false,Cobit.estimate(bill)); is(2,made[0]); is("draft",bill.status);
        is("7644.00",Cobit.total(bill).gross); is("382.20",Cobit.total(bill).less); is("7261.80",Cobit.total(bill).amount);
        bill.entries.get(0).rows.get(0).cells[1]="4"; bill.entries.get(0).item.rate=Cobit.rate("1"); is("7644.00",Cobit.sum(wall).amount);
        Cobit.convert(estimate,bill,false,()->"none"); is(1,bill.entries.size()); is(0,bill.entries.get(0).rows.size());
        is(null,Cobit.percent("0")); is(null,Cobit.percent("")); is("100",Cobit.percent("100")); is("2.5",Cobit.percent("2.5")); refused(()->Cobit.percent("100.01")); refused(()->Cobit.percent("-5")); refused(()->Cobit.percent("five"));
        is("Draft",Cobit.status("")[1]); is(false,Cobit.locked(bill)); bill.status="final"; is(true,Cobit.locked(bill));
        // Every type of contract starts complete; a version is a copy of its own, and says which levels it changes.
        for(String[] type:Contract.TYPES) {
            Contract deal=new Contract("k","k",1,0); deal.type=type[0]; deal.template(()->"t"+(++made[0]));
            is(20,deal.clauses.size()); is(6,deal.materials.size()); is("",deal.value());
            for(Contract.Clause clause:deal.clauses) is(false,clause.title.isEmpty() || clause.text.isEmpty());
        }
        Contract first=new Contract("k","k",1,0),second=new Contract("m","k",2,0); first.template(()->"t"+(++made[0])); first.discount=Cobit.percent("5"); first.status="final";
        Cobit.Item brick=new Cobit.Item("brick"); brick.name="Brickwork"; brick.unit="cu ft"; brick.rate=Cobit.rate("280");
        first.lines.add(new Contract.Line(brick,Contract.quantity("93.75"))); first.lines.add(new Contract.Line(brick.copy(),null));
        is("26250.00",first.total().gross); is("1312.50",first.total().less); is("24937.50",first.total().amount);
        second.take(first); is(false,second.locked()); is("[]",second.changes(first).toString());
        second.lines.get(0).item.rate=Cobit.rate("300"); is("280.00",Cobit.money(first.lines.get(0).item.rate)); is("[Rates]",second.changes(first).toString());
        second.materials.get(0).byClient^=true; second.clauses.get(3).text="New"; second.fields.put("site","Hospet"); is("[Client, Rates, Materials, Terms]",second.changes(first).toString()); is(false,first.clauses.get(3).text.equals("New"));
        is(null,Contract.quantity(" ")); is("1250.5",Contract.quantity("1,250.5")); refused(()->Contract.quantity("-1")); refused(()->Contract.quantity("two")); refused(()->Contract.quantity("1.2345"));
        is("Name\nRoad\nGSTIN / PAN 29X",Client.block("Name",client())); is("Name",Client.block("Name",null));
        // A finalised bill keeps the client as billed; an open one follows the client.
        Cobit.Book billed=new Cobit.Book("d",0); billed.client="Name"; billed.billed="Old\nPlace"; is("Name\nRoad\nGSTIN / PAN 29X",Client.block(billed,client()));
        billed.status="final"; is("Old\nPlace",Client.block(billed,client())); billed.billed=""; is("Name\nRoad\nGSTIN / PAN 29X",Client.block(billed,client()));
        Trades trades=trades(); is(7,trades.all.size()); is(7,trades.chosen(null).size()); is(0,trades.chosen("").size()); is("Civil Painter",trades.chosen("painter,civil").get(0).list.name+" "+trades.chosen("painter,civil").get(1).list.name);
        for(Trades.Trade each:trades.all.values()) { is(each.list.name+" v0",each.list.title()); is(true,each.list.items.size()>=20); for(Cobit.Item item:each.list.items) is(null,item.rate); }
        // A copy leaves version 0 as it was, and is version 1 with the same keys.
        Cobit.ItemList zero=trades.list("trade-civil"),own=Cobit.duplicate(zero,java.util.Collections.singletonList(zero),"n",1); is(1,own.version); is("Civil v1",own.title()); is(zero.items.get(0).key,own.items.get(0).key);
        own.items.get(0).rate=Cobit.rate("5"); zero.items.get(0).name="x"; is(false,trades.list("trade-civil").items.get(0).name.equals("x")); is(null,trades.list("trade-civil").items.get(0).rate);
        // A list without a rate for an item leaves the rate that is there, in a bill and in a contract.
        Cobit.Book priced=new Cobit.Book("p",0); priced.entries.add(new Cobit.Entry(own.items.get(0).copy())); is(1,Cobit.apply(priced,trades.list("trade-civil"))); is("5.00",Cobit.money(priced.entries.get(0).item.rate));
        Contract agreed=new Contract("p","p",1,0); agreed.lines.add(new Contract.Line(own.items.get(0).copy(),null)); agreed.take(trades.list("trade-civil")); is("5.00",Cobit.money(agreed.lines.get(0).item.rate)); is(zero.items.size(),agreed.lines.size()); is(null,trades.list("trade-none")); is(false,Trades.is("n"));
        refused(()->new Trades("= a | A\nk | Item | Nos\nk | Item | Nos")); refused(()->new Trades("= a | A\nk | Item | acre"));
        extras(); earlier();
        System.out.println("CobitTest passed");
    }
    private static Cobit.Book ra(String id,String number,String date,String status,String unit,String quantity) {
        Cobit.Book book=new Cobit.Book(id,Long.parseLong(number.replaceAll("\\D",""))); book.work="Villa"; book.client="Name"; book.number=number; book.date=date; book.status=status; book.net=true;
        Cobit.Item item=new Cobit.Item("brick"); item.name="Brickwork"; item.unit=unit; item.rate=Cobit.rate("100"); Cobit.Entry entry=new Cobit.Entry(item); if(quantity!=null) entry.rows.add(new Cobit.Row("r",unit.equals("Nos")?new String[]{"",quantity,"","",""}:new String[]{"","",quantity,"1","1"})); book.entries.add(entry); return book;
    }
    private static String billed(Cobit.Book book,Cobit.Book... others) {
        java.util.List<Cobit.Book> all=new java.util.ArrayList<>(java.util.Arrays.asList(others)); all.add(book); Cobit.subtract(book,all); Cobit.Sum sum=Cobit.sum(book.entries.get(0)); return sum.amount==null?"open":sum.quantity.toPlainString()+" "+Cobit.total(book).amount.toPlainString();
    }
    /** A later running bill bills only what earlier ones have not. */
    private static void earlier() {
        Cobit.Book one=ra("1","1","2026-12-01","final","cu m","10"),two=ra("2","2","2026-12-10","final","cu m","25"),three=ra("3","3","2026-12-20","draft","cu m","40");
        is("10.00 1000.00",billed(one,two,three)); is("[]",one.earlier.toString()); is("15.00 1500.00",billed(two,one,three)); is("[RA Bill 1 of 1 Dec 2026]",two.earlier.toString()); is("15.00 1500.00",billed(three,two,one)); is("[RA Bill 1 of 1 Dec 2026, RA Bill 2 of 10 Dec 2026]",three.earlier.toString()); is("To date 40.00, less billed before 25.00",Cobit.lessBefore(three.entries.get(0)));
        // The three together bill the whole work once.
        is("40.00",Cobit.sum(one.entries.get(0)).quantity.add(Cobit.sum(two.entries.get(0)).quantity).add(Cobit.sum(three.entries.get(0)).quantity).toPlainString());
        // New work only; a final bill; a first and final bill; an estimate.
        three.net=false; is("40.00 4000.00",billed(three,one,two)); is("",Cobit.lessBefore(three.entries.get(0))); three.net=true; three.kind="final"; is("15.00 1500.00",billed(three,one,two)); three.kind="only"; is("40.00 4000.00",billed(three,one,two)); three.kind=Cobit.ESTIMATE; is("40.00 4000.00",billed(three,one,two)); three.kind="running";
        // Not finalised, another work, another client, an estimate, a later date.
        two.status="draft"; is("30.00 3000.00",billed(three,one,two)); is("[RA Bill 2 of 10 Dec 2026]",three.waiting.toString()); two.status="final"; two.work="Shed"; is("30.00 3000.00",billed(three,one,two)); two.work=" villa "; is("15.00 1500.00",billed(three,one,two)); two.client="Other"; is("30.00 3000.00",billed(three,one,two)); two.clientId=three.clientId="c"; is("15.00 1500.00",billed(three,one,two)); two.clientId=three.clientId=""; two.client="Name";
        two.kind=Cobit.ESTIMATE; is("30.00 3000.00",billed(three,one,two)); two.kind="running"; two.date="2026-12-21"; is("30.00 3000.00",billed(three,one,two)); two.date="2026-12-20"; is("15.00 1500.00",billed(three,one,two)); two.date="2026-12-10";
        // A bill without a name of work has no earlier ones.
        three.work=two.work=""; is("40.00 4000.00",billed(three,two)); three.work=two.work="Villa"; billed(two,one);
        // Not measured yet: nothing. Less than was billed: the difference goes back.
        is("0 0.00",billed(ra("4","4","2026-12-22","draft","cu m",null),one)); is("-4.00 -400.00",billed(ra("4","4","2026-12-22","draft","cu m","6"),one));
        // Another unit of the same kind is turned into this one; a count is not. What was never billed is not subtracted.
        is("646.85 64685.00",billed(ra("4","4","2026-12-22","draft","cu ft","28.3168465920"),one)); Cobit.Book count=ra("4","4","2026-12-22","draft","Nos","6"); is("open",billed(count,one)); is(1,Cobit.total(count).open); is(false,Cobit.lessBefore(count.entries.get(0)).isEmpty());
        Cobit.Book unpriced=ra("1","1","2026-12-01","final","cu m","10"); unpriced.entries.get(0).item.rate=null; is("40.00 4000.00",billed(three,unpriced));
        // The same item from another list.
        Cobit.Book other=ra("4","4","2026-12-22","draft","cu m","12"); other.entries.get(0).item.key="z"; is("2.00 200.00",billed(other,one)); other.entries.get(0).item.name="Stone"; is("12.00 1200.00",billed(other,one));
        // A finalised correction copy stands for its original, and is reckoned from the same place.
        Cobit.Book copy=ra("9","1-C1","2026-12-01","draft","cu m","12"); copy.of="RA Bill 1"; is("30.00 3000.00",billed(three,one,copy)); copy.status="final"; is("28.00 2800.00",billed(three,one,copy)); is("[RA Bill 1-C1 of 1 Dec 2026]",three.earlier.toString());
        Cobit.Book again=ra("8","2-C1","2026-12-10","draft","cu m","26"); again.of="RA Bill 2"; is("16.00 1600.00",billed(again,one,two,three)); is("[RA Bill 1 of 1 Dec 2026]",again.earlier.toString());
    }
}

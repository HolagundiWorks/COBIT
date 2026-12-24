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
    public static void main(String[] args) {
        // Two walls less a door, in feet.
        Cobit.Entry wall=entry("sq ft","45.50",feet("Wall","2","10'6\"","9",""),feet("Door","-1","3","7",""));
        is("168.00",Cobit.sum(wall).quantity); is("7644.00",Cobit.sum(wall).amount);
        // The same wall billed by the square metre.
        wall.item.unit="sq m"; is("15.61",Cobit.sum(wall).quantity);
        is("1.000",Cobit.quantity(feet("Sand","","10","10","1"),Cobit.unit("brass")));
        is("0.900",Cobit.quantity(Cobit.typed(null,false,new String[]{"","3","2","1.5","0.1"}),Cobit.unit("cu m")));
        is("1.235",Cobit.quantity(feet("Steel","1.2345","","",""),Cobit.unit("MT")));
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
        is("7.5",Cobit.typed(null,false,new String[]{"","","10-2.5","",""})[2]);
        is("6",Cobit.quantity(Cobit.typed(null,false,new String[]{"","2x3","","",""}),Cobit.unit("Nos")).stripTrailingZeros().toPlainString());
        String[] exact={"","","1.23456","",""};
        is("1.23456",Cobit.typed(exact,false,new String[]{"","","1.235","",""})[2]); is("1.23456",Cobit.typed(exact,true,new String[]{"","",Cobit.length("1.23456",true),"",""})[2]);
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
        System.out.println("CobitTest passed");
    }
}

package local.dashboard;

import java.math.BigDecimal;

public final class MeasurementTest {
    public static void main(String[] args) {
        check(false,"4","","","","4.00 Nos");
        check(false,"2","3.5","","","7.00 Rm");
        check(false,"2","3","4","","24.00 sq m");
        check(false,"2","3","4","0.5","12.00 cu m");
        check(false,"","","4","3","12.00 sq m");
        check(false,"-1","1.2","2.1","","-2.52 sq m");
        check(true,"2","10 6","","","21.00 Rft");
        check(true,"","10'6\"","12'","","126.00 sq ft");
        check(true,"","10' 6 1/2\"","2","","21.08 sq ft");
        check(true,"","6\"","12","10.5","63.00 cu ft");
        check(true,"","10'6\"+2'","","","12.50 Rft");
        check(true,"","10′6″−6″","","","10.00 Rft");
        check(true,"","10+2","","","12.00 Rft");
        check(false,"","3−0.5","2","","5.00 sq m");
        same(length("",false),null);
        same(Measurement.total(null,false,null,null,null),null);
        // What the table shows must read back as the same length, in either unit.
        for(String typed:new String[]{"10 6","10' 1/2\"","3/4\"","0' 11 15/16\"","1250"}) {
            BigDecimal metres=length(typed,true);
            same(length(Measurement.format(metres,true),true).compareTo(metres),0);
        }
        same(Measurement.format(length("10",true),false),"3.05");
        same(Measurement.format(length("3.05",false),true),"10' 1/16\"");
        for(String bad:new String[]{"abc","10''","1/0\""}) {
            try { length(bad,true); throw new AssertionError("accepted "+bad); }
            catch(IllegalArgumentException | ArithmeticException expected) { }
        }
        // A calculation in a size box is worked out, and noted in the description.
        same(length("2+3+(4×3)−6",false).toPlainString(),"11.00"); same(Measurement.format(length("2+3+(4×3)−6",true),true),"11' 0\"");
        same(Measurement.format(length("2×(10'6\"−1' 3\")+9\"",true),true),"19' 3\""); same(Measurement.format(length("(5' 1/2\"+6\")÷2",true),true),"2' 9 1/4\"");
        same(Measurement.sum("10'6\""),false); same(Measurement.sum("−1"),false); same(Measurement.sum("3+2"),true);
        same(Measurement.noted("Wall","Length","2+3+(4×3)−6"),"Wall [Length = 2+3+(4×3)−6]"); same(Measurement.noted("Wall [Length = 2+3] [Height = 1+2]","Length","4×2"),"Wall [Height = 1+2] [Length = 4×2]");
        // Shown apart: the words by themselves, and each calculation with its size. What is stored does not change.
        String both="Wall [east] [Length = 2+3+(4×3)−6] [Height/Depth = 1+2]"; same(Measurement.plain(both),"Wall [east]"); same(Measurement.notes(both),"[Length = 2+3+(4×3)−6] [Height/Depth = 1+2]"); same(Measurement.plain(both)+" "+Measurement.notes(both),both);
        same(Measurement.behind(both,2,null),"2+3+(4×3)−6"); same(Measurement.behind(both,3,null),""); same(Measurement.behind(both,4,null),"1+2"); same(Measurement.behind("A [Depth = 1+1]",4,"Depth"),"1+1"); same(Measurement.behind("A [Length = 1+1]",3,"Breadth"),"");
        same(Measurement.noted("Wall [Length = 2+3]","Length","5"),"Wall"); same(Measurement.noted("","Length","2+3"),"[Length = 2+3]");
        System.out.println("Measurement units, totals and feet-inches passed.");
    }

    private static BigDecimal length(String text,boolean imperial) { return Measurement.length(text,imperial); }

    private static void check(boolean imperial,String nos,String l,String b,String h,String expected) {
        Measurement.Total total=Measurement.total(Measurement.count(nos),imperial,
            length(l,imperial),length(b,imperial),length(h,imperial));
        same(ArchiCalc.number(total.quantity)+" "+total.uom,expected);
    }

    private static void same(Object actual,Object expected) {
        if(actual==null?expected!=null:!actual.equals(expected)) throw new AssertionError("expected "+expected+" but was "+actual);
    }
}

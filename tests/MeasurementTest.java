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
        same(Measurement.format(length("10",true),false),"3.048");
        same(Measurement.format(length("3.048",false),true),"10' 0\"");
        for(String bad:new String[]{"abc","10''","1/0\""}) {
            try { length(bad,true); throw new AssertionError("accepted "+bad); }
            catch(IllegalArgumentException | ArithmeticException expected) { }
        }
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

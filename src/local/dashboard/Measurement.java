package local.dashboard;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One line of a site measurement. Lengths are kept in metres whatever unit they were typed in, so switching a note
 * between metric and imperial never changes what was measured.
 */
final class Measurement {
    private static final MathContext MATH=MathContext.DECIMAL128;
    private static final BigDecimal FOOT=new BigDecimal("0.3048"), TWELVE=BigDecimal.valueOf(12);
    // 10'  10' 6  10'6"  10 6 1/2  (feet, then whole inches and/or a fraction)
    private static final Pattern FEET=Pattern.compile("(\\d+(?:\\.\\d+)?)(?:\\s*'\\s*-?\\s*|\\s+)(?:(\\d+(?:\\.\\d+)?)(?![\\d./]))?\\s*(?:(\\d+)/(\\d+))?\\s*\"?");
    private static final Pattern INCHES=Pattern.compile("(?:(\\d+(?:\\.\\d+)?)(?![\\d./]))?\\s*(?:(\\d+)/(\\d+))?\\s*\"");

    /** A quantity and its unit of measure. */
    static final class Total {
        final BigDecimal quantity;
        final String uom;
        Total(BigDecimal quantity,String uom) { this.quantity=quantity; this.uom=uom; }
    }

    private Measurement() { }

    /** A count such as 4, or -1 for a deduction. Null when left blank. */
    static BigDecimal count(String text) {
        return text.trim().isEmpty()?null:ArchiCalc.evaluate(text.trim());
    }

    /**
     * A typed length in metres, or null when left blank. Imperial reads 10'6" or "10 6" as ten feet six inches, and a
     * bare number as feet; lengths may be added and subtracted.
     */
    static BigDecimal length(String text,boolean imperial) {
        String value=text.replace('\u2032','\'').replace('\u2019','\'').replace('\u2033','"').replace('\u201d','"').replace(",","").trim();
        if(value.isEmpty()) return null;
        if(!imperial) return ArchiCalc.evaluate(value);
        // With no foot or inch mark it is plain arithmetic in feet.
        if(value.indexOf('\'')<0 && value.indexOf('"')<0 && !value.matches("\\d+(\\.\\d+)?\\s+[\\d ./]+"))
            return ArchiCalc.evaluate(value).multiply(FOOT,MATH);
        BigDecimal sum=BigDecimal.ZERO;
        for(String term:value.split("(?=[+\u2212])")) {
            term=term.trim();
            boolean minus=term.startsWith("\u2212");
            if(minus || term.startsWith("+")) term=term.substring(1).trim();
            sum=minus?sum.subtract(one(term),MATH):sum.add(one(term),MATH);
        }
        return sum;
    }

    /** A single feet-and-inches length, or a plain number of feet, in metres. */
    private static BigDecimal one(String value) {
        Matcher inches=INCHES.matcher(value);
        if(inches.matches()) return inches(inches.group(1),inches.group(2),inches.group(3)).divide(TWELVE,MATH).multiply(FOOT,MATH);
        Matcher feet=FEET.matcher(value);
        if(feet.matches()) {
            BigDecimal rest=inches(feet.group(2),feet.group(3),feet.group(4)).divide(TWELVE,MATH);
            return new BigDecimal(feet.group(1)).add(rest).multiply(FOOT,MATH);
        }
        return ArchiCalc.evaluate(value).multiply(FOOT,MATH);
    }
    private static BigDecimal inches(String whole,String over,String under) {
        BigDecimal value=whole==null?BigDecimal.ZERO:new BigDecimal(whole);
        if(over!=null) value=value.add(new BigDecimal(over).divide(new BigDecimal(under),MATH));
        return value;
    }

    /** A stored length written in the note's unit: metres to the millimetre, or feet and inches. */
    static String format(BigDecimal metres,boolean imperial) {
        if(metres==null) return "";
        if(imperial) return ArchiCalc.feetAndInches(metres.divide(FOOT,MATH));
        return metres.setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /**
     * Nos times whichever of length, breadth and height are given. None is a plain count, one a running length, two an
     * area and three a volume. Null when nothing at all is given.
     */
    static Total total(BigDecimal nos,boolean imperial,BigDecimal... metres) {
        BigDecimal product=nos==null?BigDecimal.ONE:nos;
        int dimensions=0;
        for(BigDecimal side:metres) {
            if(side==null) continue;
            product=product.multiply(imperial?side.divide(FOOT,MATH):side,MATH);
            dimensions++;
        }
        if(dimensions==0 && nos==null) return null;
        String[] units=imperial?new String[]{"Nos","Rft","sq ft","cu ft"}:new String[]{"Nos","Rm","sq m","cu m"};
        return new Total(product,units[dimensions]);
    }
}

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
    private static final BigDecimal FOOT=new BigDecimal("0.3048"), TWELVE=BigDecimal.valueOf(12), /** Below this a length is a thickness, shown in millimetres when centimetres do not do. */ THIN=new BigDecimal("0.3");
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
        if(!imperial) {
            if(value.matches("(?i).*\\d\\s*mm")) return ArchiCalc.evaluate(value.replaceAll("(?i)\\s*mm$","")).movePointLeft(3);
            // To the centimetre, and thicknesses to the millimetre.
            BigDecimal metres=ArchiCalc.evaluate(value); return metres.abs().compareTo(THIN)<0?metres.setScale(3,RoundingMode.HALF_UP):metres.setScale(2,RoundingMode.HALF_UP);
        }
        // With no foot or inch mark it is plain arithmetic in feet.
        if(value.indexOf('\'')<0 && value.indexOf('"')<0 && !value.matches("\\d+(\\.\\d+)?\\s+[\\d ./]+"))
            return ArchiCalc.evaluate(value).multiply(FOOT,MATH);
        // Feet and inches inside a calculation: each length becomes its feet, and the rest is arithmetic.
        if(value.matches("(?s).*[()×÷].*")) return ArchiCalc.evaluate(marked(value)).multiply(FOOT,MATH);
        BigDecimal sum=BigDecimal.ZERO;
        for(String term:value.split("(?=[+\u2212])")) {
            term=term.trim();
            boolean minus=term.startsWith("\u2212");
            if(minus || term.startsWith("+")) term=term.substring(1).trim();
            sum=minus?sum.subtract(one(term),MATH):sum.add(one(term),MATH);
        }
        return sum;
    }

    private static final Pattern MARKED=Pattern.compile("(?:(\\d+(?:\\.\\d+)?)'\\s*)?(?:(\\d+(?:\\.\\d+)?)(?![\\d./]))?\\s*(?:(\\d+)/(\\d+))?\\s*(\"?)");
    /** 2×10'6" as 2×((10×12+6)÷12). */
    private static String marked(String value) {
        StringBuilder text=new StringBuilder();
        for(int at=0;at<value.length();) {
            Matcher one=MARKED.matcher(value).region(at,value.length());
            if(Character.isDigit(value.charAt(at)) && one.lookingAt() && (one.group(1)!=null || !one.group(5).isEmpty())) {
                text.append("((").append(one.group(1)==null?"0":one.group(1)).append("×12+").append(one.group(2)==null?"0":one.group(2));
                if(one.group(3)!=null) text.append('+').append(one.group(3)).append('÷').append(one.group(4));
                text.append(")÷12)"); at=one.end();
            } else if(Character.isDigit(value.charAt(at))) { int end=at; while(end<value.length() && (Character.isDigit(value.charAt(end)) || value.charAt(end)=='.')) end++; text.append(value,at,end); at=end; }
            else text.append(value.charAt(at++));
        }
        return text.toString();
    }

    /** Whether this is worked out rather than read, such as 2+3+(4×3)−6. */
    static boolean sum(String typed) { return typed.trim().matches("(?s).+[+−×÷()].*|\\(.*"); }
    /** The description with the calculation behind this size noted at its end, in place of the one noted before; without one if the size was simply typed. */
    static String noted(String words,String size,String typed) {
        String plain=words.replaceAll("\\s*\\["+Pattern.quote(size)+" = [^\\]]*\\]","").trim(); if(!sum(typed)) return plain;
        String all=(plain+" ["+size+" = "+typed.trim()+"]").trim(); return all.length()>300?plain:all;
    }

    private static final Pattern NOTES=Pattern.compile("\\s*\\[(Length|Breadth|Breadth or height|Height|Height/Depth|Depth|Thickness|Bar dia) = ([^\\]]*)\\]");
    /** The description by itself, without the calculations noted in it. */
    static String plain(String words) { return NOTES.matcher(words).replaceAll("").trim(); }
    /** Only the calculations noted in a description, as they are stored. */
    static String notes(String words) { StringBuilder all=new StringBuilder(); Matcher one=NOTES.matcher(words); while(one.find()) all.append(all.length()==0?"":" ").append(one.group().trim()); return all.toString(); }
    /** The calculation noted for the size in this cell, from 2, or nothing. `called` is what the size is called for its work, and may be null. */
    static String behind(String words,int cell,String called) {
        Matcher one=NOTES.matcher(words); String usual=cell==2?"Length":cell==3?"Breadth":"Height"; String found="";
        while(one.find()) if(one.group(1).equals(called) || called==null && (one.group(1).equals(usual) || cell==4 && one.group(1).equals("Height/Depth"))) found=one.group(2);
        return found;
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

    /** A stored length written in the note's unit: metres to two decimals, a thickness such as 115 mm, or feet and inches. */
    static String format(BigDecimal metres,boolean imperial) {
        if(metres==null) return "";
        if(imperial) return ArchiCalc.feetAndInches(metres.divide(FOOT,MATH));
        BigDecimal fine=metres.setScale(3,RoundingMode.HALF_UP);
        if(fine.abs().compareTo(THIN)<0 && fine.stripTrailingZeros().scale()>2) return millimetres(metres);
        return metres.setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    static String millimetres(BigDecimal metres) { return metres.movePointRight(3).setScale(0,RoundingMode.HALF_UP).toPlainString()+" mm"; }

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

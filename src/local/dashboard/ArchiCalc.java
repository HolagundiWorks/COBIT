package local.dashboard;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java port of ArchiCalc.Core (HolagundiWorks/Archi-Calc, Apache-2.0). Top-level × separates dimensions:
 * one factor is a length, two an area, three or more a volume. Feet and inches are converted to metres.
 * Unlike the original, the minus sign − always subtracts; only a hyphen joins feet to inches (10'-6").
 */
final class ArchiCalc {
    private static final MathContext MATH=MathContext.DECIMAL128;
    private static final BigDecimal FOOT=new BigDecimal("0.3048"), INCH=new BigDecimal("0.0254");
    private static final Pattern FEET=Pattern.compile("(\\d+(?:\\.\\d+)?)'\\s*(?:-?\\s*(\\d+(?:\\.\\d+)?)(?![\\d.'])\"?)?");
    private static final Pattern INCHES=Pattern.compile("(\\d+(?:\\.\\d+)?)\"");

    static final class Measure {
        final BigDecimal metric;
        final int dimensions; // 1 length, 2 area, 3 volume
        final boolean imperial;
        Measure(BigDecimal metric,int dimensions,boolean imperial) { this.metric=metric; this.dimensions=dimensions; this.imperial=imperial; }
        BigDecimal feet() { return metric.divide(FOOT.pow(dimensions),MATH); }
        String metricUnit() { return dimensions==1?"m":dimensions==2?"m²":"m³"; }
        String feetUnit() { return dimensions==1?"ft":dimensions==2?"ft²":"ft³"; }
    }

    static Measure measure(String expression) {
        String text=expression.replace('′','\'').replace('″','"').replace('’','\'').replace('”','"').trim();
        List<String> factors=factors(text);
        BigDecimal product=BigDecimal.ONE;
        for(String factor:factors) product=product.multiply(toMetres(factor),MATH);
        return new Measure(product,Math.min(3,factors.size()),text.indexOf('\'')>=0 || text.indexOf('"')>=0);
    }

    private static List<String> factors(String text) {
        List<String> result=new ArrayList<>();
        StringBuilder current=new StringBuilder();
        int depth=0;
        for(char c:text.toCharArray()) {
            if(c=='(') depth++;
            if(c==')') depth--;
            if(depth==0 && (c=='x' || c=='X' || c=='*' || c=='×')) {
                if(!current.toString().trim().isEmpty()) result.add(current.toString().trim());
                current.setLength(0);
            } else current.append(c);
        }
        if(!current.toString().trim().isEmpty()) result.add(current.toString().trim());
        if(result.isEmpty()) result.add(text.isEmpty()?"0":text);
        return result;
    }

    private static BigDecimal toMetres(String factor) {
        Matcher feet=FEET.matcher(factor.replaceAll("[xX×]","*"));
        StringBuffer converted=new StringBuffer();
        while(feet.find()) {
            BigDecimal metres=new BigDecimal(feet.group(1)).multiply(FOOT);
            if(feet.group(2)!=null) metres=metres.add(new BigDecimal(feet.group(2)).multiply(INCH));
            feet.appendReplacement(converted,metres.toPlainString());
        }
        feet.appendTail(converted);
        Matcher inches=INCHES.matcher(converted.toString());
        StringBuffer text=new StringBuffer();
        while(inches.find()) inches.appendReplacement(text,new BigDecimal(inches.group(1)).multiply(INCH).toPlainString());
        inches.appendTail(text);
        return evaluate(text.toString().trim().isEmpty()?"0":text.toString());
    }

    static BigDecimal evaluate(String expression) {
        Parser parser=new Parser(expression.replace('×','*').replace('÷','/').replace('−','-'));
        BigDecimal value=parser.sum();
        parser.skip();
        if(parser.at<parser.text.length()) throw new IllegalArgumentException("Unexpected "+parser.text.charAt(parser.at));
        return value;
    }

    private static final class Parser {
        final String text;
        int at, depth;
        Parser(String text) { this.text=text; }
        void skip() { while(at<text.length() && Character.isWhitespace(text.charAt(at))) at++; }
        boolean take(char c) { skip(); if(at<text.length() && text.charAt(at)==c) { at++; return true; } return false; }
        BigDecimal sum() {
            BigDecimal value=term();
            while(true) {
                if(take('+')) value=value.add(term(),MATH);
                else if(take('-')) value=value.subtract(term(),MATH);
                else return value;
            }
        }
        BigDecimal term() {
            BigDecimal value=factor();
            while(true) {
                if(take('*')) value=value.multiply(factor(),MATH);
                else if(take('/')) {
                    BigDecimal divisor=factor();
                    if(divisor.signum()==0) throw new ArithmeticException("Cannot divide by zero");
                    value=value.divide(divisor,MATH);
                } else return value;
            }
        }
        BigDecimal factor() {
            if(++depth>64) throw new IllegalArgumentException("Too deeply nested");
            try {
                if(take('-')) return factor().negate();
                if(take('+')) return factor();
                if(take('(')) {
                    BigDecimal value=sum();
                    if(!take(')')) throw new IllegalArgumentException("Expected )");
                    return value;
                }
                int start=at;
                while(at<text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at)=='.')) at++;
                if(start==at) throw new IllegalArgumentException("Incomplete");
                return new BigDecimal(text.substring(start,at));
            } finally { depth--; }
        }
    }

    /** Two decimals with thousands separators. */
    static String number(BigDecimal value) {
        return new DecimalFormat("#,##0.00",DecimalFormatSymbols.getInstance(Locale.US)).format(value.setScale(2,RoundingMode.HALF_UP));
    }

    /** Decimal feet as feet and inches, to the nearest sixteenth of an inch. */
    static String feetAndInches(BigDecimal feet) {
        // Any size: a slip of the finger can make a very long number, and it has to be shown to be put right.
        java.math.BigInteger[] parts=feet.abs().multiply(BigDecimal.valueOf(192)).setScale(0,RoundingMode.HALF_UP).toBigInteger()
            .divideAndRemainder(java.math.BigInteger.valueOf(192));
        java.math.BigInteger whole=parts[0];
        long steps=parts[1].longValue(), inches=steps/16, numerator=steps%16, denominator=16;
        String text=String.valueOf(inches);
        if(numerator!=0) {
            while(numerator%2==0) { numerator/=2; denominator/=2; }
            text=(inches==0?"":inches+" ")+numerator+"/"+denominator;
        }
        return (feet.signum()<0 && (steps!=0 || whole.signum()!=0)?"-":"")+String.format(Locale.US,"%,d",whole)+"' "+text+"\"";
    }
}

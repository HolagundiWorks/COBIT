package local.dashboard;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * How an item of work is measured: which sizes are asked for, what they are called, and which of them are the same in
 * every measurement, such as the thickness of a 9 inch wall. The same class is in both apps, so change it in both.
 */
final class Shape {
    /** The stored name and the one shown. The empty one goes by the unit and the name of the work. */
    static final String[][] FORMS={{"","Automatic"},{"lb","Length × breadth"},{"lh","Length × height"},{"lx","Length × breadth or height"},{"steel","Length × bar dia"},{"nos","Quantity only"}};
    private static final Pattern FLAT=word("floor|slab|\\broof|ceiling|terrace|paving|screed|soling|balcony|termite|\\bbed\\b|platform"),
        UP=word("\\bwall|skirting|dado|partition|parapet|column|wardrobe|\\bdoor|window|grill|gate|facade|riser"),
        FLATTISH=word("tile|granite|marble|kota|stone flooring"), UPRIGHT=word("plaster|brick|block|masonry"),
        DEEP=word("excavat|trench|\\bpit\\b|backfill|filling"), THIN=word("slab|pcc|1:4:8|floor|screed|soling|\\broad"),
        STEEL=word("\\bsteel|\\btmt\\b|reinforce|\\brebar"),
        SAYS=Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(inch|\"|″|mm)",Pattern.CASE_INSENSITIVE);
    private static Pattern word(String any) { return Pattern.compile(any,Pattern.CASE_INSENSITIVE); }

    String form="";
    /** Length, breadth and height in metres; empty where it is measured. */
    final String[] fixed={"","",""};

    Shape copy() { Shape copy=new Shape(); copy.form=form; System.arraycopy(fixed,0,copy.fixed,0,3); return copy; }
    boolean plain() { return form.isEmpty() && !anyFixed(); }
    boolean anyFixed() { return !(fixed[0]+fixed[1]+fixed[2]).isEmpty(); }
    @Override public String toString() { return form+"|"+String.join("|",fixed); }

    /** The forms that a unit can be measured by, as indexes in FORMS. */
    static int[] choices(String unit) { switch(dimensions(unit)) { case 2: return new int[]{0,1,2,3}; case 0: return weight(unit)?new int[]{0,4,5}:new int[]{0}; default: return new int[]{0}; } }
    static boolean weight(String unit) { return unit.equals("kg") || unit.equals("MT"); }
    private static int dimensions(String unit) {
        switch(unit) { case "Rft": case "Rm": return 1; case "sq ft": case "sq m": return 2; case "cu ft": case "cu m": case "brass": return 3; default: return 0; }
    }

    /** Weighed by length and diameter, at d²/162 kg for a metre. */
    boolean steel(String unit,String work) { return weight(unit) && (form.equals("steel") || form.isEmpty() && STEEL.matcher(work).find()); }

    /** What length, breadth and height are called for this work; null for those it does not have. */
    String[] names(String unit,String work) {
        boolean flat=FLAT.matcher(work).find(),up=UP.matcher(work).find();
        if(!flat && !up) { up=UPRIGHT.matcher(work).find(); flat=!up && FLATTISH.matcher(work).find(); }
        switch(dimensions(unit)) {
            case 0: return steel(unit,work)?new String[]{"Length","Bar dia",null}:new String[3];
            case 1: return new String[]{"Length",null,null};
            case 2: {
                String now=form.startsWith("l")?form:flat==up?"lx":flat?"lb":"lh";
                return now.equals("lh")?new String[]{"Length",null,"Height"}:new String[]{"Length",now.equals("lb")?"Breadth":"Breadth or height",null};
            }
            default: return DEEP.matcher(work).find()?new String[]{"Length","Breadth","Depth"}:up && !flat?new String[]{"Length","Thickness","Height"}:THIN.matcher(work).find()?new String[]{"Length","Breadth","Thickness"}:new String[]{"Length","Breadth","Height or depth"};
        }
    }

    /** The sizes to ask for in this measurement. One taken already by other sizes of the same number keeps those. */
    boolean[] asked(String unit,String work,String[] cells) {
        String[] names=names(unit,work); boolean[] asked=new boolean[3]; int needs=0,has=0; boolean fits=true;
        for(int i=0;i<3;i++) { asked[i]=names[i]!=null; if(asked[i]) needs++; if(!cells[i+2].isEmpty()) { has++; fits&=asked[i]; } }
        if(!fits) for(int i=0;i<3;i++) asked[i]=has==needs?!cells[i+2].isEmpty():asked[i] || !cells[i+2].isEmpty();
        return asked;
    }

    /** Puts the fixed sizes into a measurement. */
    String[] settle(String unit,String work,String[] cells) {
        String[] names=names(unit,work); boolean any=false; for(int i=2;i<5;i++) any|=!cells[i].isEmpty(); any|=!cells[1].isEmpty();
        if(any) for(int i=0;i<3;i++) if(names[i]!=null && !fixed[i].isEmpty()) cells[i+2]=fixed[i];
        return cells;
    }
    /** The first size of this measurement that is not the fixed one, or null. */
    String broken(String unit,String work,String[] cells) {
        String[] names=names(unit,work);
        for(int i=0;i<3;i++) if(names[i]!=null && !fixed[i].isEmpty() && (cells[i+2].isEmpty() || new BigDecimal(cells[i+2]).compareTo(new BigDecimal(fixed[i]))!=0)) return names[i];
        return null;
    }

    /** A stored size as it is shown; `cell` is its place in the measurement, from 2. */
    String show(String unit,String work,int cell,String stored,boolean imperial) {
        if(stored.isEmpty()) return "";
        if(cell==3 && steel(unit,work)) return Measurement.millimetres(new BigDecimal(stored));
        return Measurement.format(new BigDecimal(stored),imperial);
    }
    /** What was typed for a size, in metres; null when blank. */
    BigDecimal read(String unit,String work,int cell,String typed,boolean imperial) {
        if(cell!=3 || !steel(unit,work)) return Measurement.length(typed,imperial);
        String text=typed.replaceAll("(?i)\\s*mm\\s*$","").trim(); if(text.isEmpty()) return null;
        BigDecimal dia=ArchiCalc.evaluate(text);
        if(dia.signum()<=0 || dia.compareTo(new BigDecimal(100))>0) throw new IllegalArgumentException("A bar dia is in millimetres");
        return dia.movePointLeft(3);
    }

    /** The fixed sizes in words: Thickness 9″. Empty when there are none. */
    String about(String unit,String work,boolean imperial) {
        String[] names=names(unit,work); StringBuilder text=new StringBuilder();
        for(int i=0;i<3;i++) if(names[i]!=null && !fixed[i].isEmpty()) text.append(text.length()==0?"":", ").append(names[i]).append(' ').append(show(unit,work,i+2,fixed[i],imperial));
        return text.toString();
    }

    /** Fixes the thickness that the name of the work itself gives, such as Brickwork 9 inch in cu m. */
    void fromName(String unit,String work) {
        if(dimensions(unit)!=3 || anyFixed()) return;
        String[] names=names(unit,work); java.util.regex.Matcher says=SAYS.matcher(work);
        for(int i=1;i<3;i++) if("Thickness".equals(names[i]) && says.find()) {
            BigDecimal size=new BigDecimal(says.group(1)).multiply(new BigDecimal(says.group(2).equalsIgnoreCase("mm")?"0.001":"0.0254")).stripTrailingZeros();
            if(size.compareTo(new BigDecimal("0.6"))<=0) fixed[i]=size.toPlainString();
            return;
        }
    }
}

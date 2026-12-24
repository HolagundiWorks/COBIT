package local.dashboard;

import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Arrays;

/** How items are measured, the seals of what was taken on site, and what a correction copy keeps. Both apps have it. */
public final class ShapeTest {
    private static void is(Object want,Object got) { if(!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError("expected "+want+" but got "+got); }
    private static String names(String unit,String work) { return Arrays.toString(new Shape().names(unit,work)); }

    public static void main(String[] args) throws Exception {
        // Only the sizes that the unit and the work need.
        is("[Length, null, Height]",names("sq ft","Internal wall painting")); is("[Length, Breadth, null]",names("sq ft","Vitrified tile flooring")); is("[Length, Breadth or height, null]",names("sq m","Painting, two coats"));
        is("[Length, null, Height]",names("sq ft","Wall tiles")); is("[Length, null, null]",names("Rft","Skirting 4 inch")); is("[null, null, null]",names("Nos","Door")); is("[null, null, null]",names("LS","Cleaning"));
        is("[Length, Thickness, Height]",names("cu m","Brick wall 9 inch")); is("[Length, Breadth, Thickness]",names("cu ft","RCC slab")); is("[Length, Breadth, Depth]",names("cu m","Excavation for footings")); is("[Length, Breadth, Height or depth]",names("cu m","RCC M20"));
        is("[Length, Bar dia, null]",names("kg","TMT steel reinforcement")); is("[null, null, null]",names("kg","Welding"));
        Shape high=new Shape(); high.form="lb"; is("[Length, Breadth, null]",Arrays.toString(high.names("sq ft","Internal wall painting")));
        // A thickness that is always the same.
        Shape wall=new Shape(); wall.fromName("cu m","Brick wall 9 inch"); is("0.2286",wall.fixed[1]); is("Thickness 0' 9\"",wall.about("cu m","Brick wall 9 inch",true)); is("Thickness 229 mm",wall.about("cu m","Brick wall 9 inch",false));
        String[] cells=wall.settle("cu m","Brick wall 9 inch",new String[]{"","1","3","","2"}); is("0.2286",cells[3]); is(null,wall.broken("cu m","Brick wall 9 inch",cells)); cells[3]="0.1"; is("Thickness",wall.broken("cu m","Brick wall 9 inch",cells));
        is("[, , , , ]",Arrays.toString(wall.settle("cu m","Brick wall 9 inch",new String[]{"","","","",""})));
        Shape plain=new Shape(); plain.fromName("sq ft","Plaster 12 mm"); is(false,plain.anyFixed()); Shape half=new Shape(); half.fromName("cu ft","Brick wall 115 mm"); is("0.115",half.fixed[1]);
        // One taken by other sizes keeps them.
        is("[true, false, true]",Arrays.toString(new Shape().asked("sq ft","Wall tiles",new String[]{"","","","",""}))); is("[true, true, false]",Arrays.toString(new Shape().asked("sq ft","Wall tiles",new String[]{"","","3","2",""})));
        Shape bar=new Shape(); is("0.012",bar.read("kg","TMT bars",3,"12",true)); is("12 mm",bar.show("kg","TMT bars",3,"0.012",true)); try { bar.read("kg","TMT bars",3,"1200",true); throw new AssertionError(); } catch(IllegalArgumentException wanted) { }

        // A seal fits its own figures and no others; the description is free.
        KeyPairGenerator maker=KeyPairGenerator.getInstance("EC"); maker.initialize(256); KeyPair keys=maker.generateKeyPair();
        String[] taken={"North wall","1","3.048","0.2286","3"}; Seal seal=Seal.make(keys.getPrivate(),keys.getPublic(),"P26001/r1","brick",taken,15.268911,76.387122,8,1798089120000L);
        is(true,seal.holds("brick",taken)); is(true,Seal.read(seal.text()).holds("brick",taken)); is(true,seal.holds("brick",new String[]{"South wall","1","3.048","0.2286","3"}));
        is(false,seal.holds("brick",new String[]{"North wall","2","3.048","0.2286","3"})); is(false,seal.holds("plaster",taken));
        is(false,Seal.read(seal.text().replace("15.268911","15.268912")).holds("brick",taken)); is(false,Seal.read(seal.text().replace("|8|","|9|")).holds("brick",taken)); is(false,Seal.read(seal.text().replace("P26001/r1","P26001/r2")).holds("brick",taken));
        is(null,Seal.read("")); is(null,Seal.read("a|b|c|d|e|f")); is("15.26891, 76.38712 ±8 m",seal.where());

        // In an original changed figures lose the seal, a changed description does not.
        String[] renamed=taken.clone(),longer=taken.clone(); renamed[0]="South wall"; longer[2]="4"; Mark mark=new Mark(); mark.seal=seal;
        mark.edit(taken,renamed,false,null); is(seal,mark.seal); mark.edit(renamed,longer,false,null); is(null,mark.seal); is("",mark.change);
        // In a correction copy the original and its seal are kept, and come back with its figures.
        Seal fresh=Seal.make(keys.getPrivate(),keys.getPublic(),"P26001/r1","brick",longer,15.27,76.38,5,1798089190000L); mark=new Mark(); mark.seal=seal;
        mark.edit(taken,longer,true,fresh); is(Mark.CHANGED,mark.change); is(fresh,mark.seal); is(seal,mark.wasSeal); is("3.048",mark.was[2]); mark.edit(longer,taken,true,null); is("",mark.change); is(seal,mark.seal); is(null,mark.was);
        is(false,mark.remove()); is(true,mark.gone()); mark.back(); is(false,mark.gone()); mark.change=Mark.ADDED; is(true,mark.remove());
        System.out.println("ShapeTest passed");
    }
}

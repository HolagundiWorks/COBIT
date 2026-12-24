package local.dashboard;

/** What the contractor should know before billing measurements from the site, in the same words on the phone and the PC. */
final class SiteNotes {
    private SiteNotes() { }

    static String of(CobitStore.Arrival here,Cobit.Total total) {
        java.util.List<String> notes=new java.util.ArrayList<>();
        if(total.open>0) notes.add(total.open+(total.open==1?" item":" items")+" cannot be billed yet: check the measurements.");
        return of(here,total,notes);
    }
    /** With what the file says of where it was measured. */
    static String of(SiteFile file,CobitStore.Arrival here,Cobit.Total total) {
        java.util.List<String> notes=new java.util.ArrayList<>(); int rows=0; for(SiteFile.Row row:file.rows) if(!row.mark.gone()) rows++; int sealed=file.sealed();
        if(file.correction()) notes.add("This is a correction copy with "+(file.changed()==1?"1 change":file.changed()+" changes")+", each marked in the bill. The original bill stays as it is.");
        notes.add(sealed==0?"None of these were GPS tagged on site.":sealed==rows?"All were taken on site and carry a GPS tag that fits their figures.":sealed+" of "+rows+" were taken on site and carry a GPS tag. The others were not, or were edited since.");
        if(file.broken>0) notes.add("Careful: "+(file.broken==1?"1 GPS tag does":file.broken+" GPS tags do")+" not fit the figures. They were changed outside the app, and the "+(file.broken==1?"tag is":"tags are")+" left out.");
        if(total.open>0) notes.add(total.open+(total.open==1?" item":" items")+" cannot be billed yet: check the measurements.");
        return of(here,total,notes);
    }
    private static String of(CobitStore.Arrival here,Cobit.Total total,java.util.List<String> notes) {
        if(here.before!=null) notes.add("An earlier copy of these is in "+Cobit.label(here.before)+". Its measurements and rates are replaced; the rest of it stays.");
        if(here.newer!=null) notes.add(here.newer.label()+" was finalised after the rate list was sent. These rates are of "+here.contract.label()+", by which the work was measured.");
        return String.join("\n",notes);
    }
}

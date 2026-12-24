package local.dashboard;

/**
 * What is known of one measurement besides its figures: where it was taken, and in a correction copy what it was before.
 * The same class is in both apps, so change it in both.
 */
final class Mark {
    static final String CHANGED="changed",ADDED="added",GONE="removed";
    /** Null if it was not taken on site, or was edited since. */ Seal seal;
    /** Only in a correction copy: empty while it is as in the original. */ String change="";
    /** The original of a changed one. */ String[] was; Seal wasSeal;

    Mark copy() { Mark copy=new Mark(); copy.seal=seal; copy.change=change; copy.was=was==null?null:was.clone(); copy.wasSeal=wasSeal; return copy; }
    /** Taken out in a correction copy; it stays on show and counts for nothing. */
    boolean gone() { return change.equals(GONE); }
    static boolean sizes(String[] one,String[] other) { for(int i=1;i<5;i++) if(!one[i].equals(other[i])) return false; return true; }

    /** Follows an edit. The description may change freely; changed figures lose their seal, and in a correction copy can have a new one. */
    void edit(String[] from,String[] to,boolean correction,Seal fresh) {
        boolean same=sizes(from,to);
        if(!correction) { if(!same) seal=null; return; }
        if(change.isEmpty() && !java.util.Arrays.equals(from,to)) { was=from.clone(); wasSeal=seal; change=CHANGED; }
        if(!same) seal=fresh;
        if(change.equals(CHANGED) && sizes(was,to)) { seal=wasSeal; if(was[0].equals(to[0])) back(); }
    }
    /** Takes it out of a correction copy, or puts it back. True if it was only added there and can go altogether. */
    boolean remove() { if(change.equals(ADDED)) return true; if(change.equals(CHANGED)) return false; change=GONE; return false; }
    void back() { change=""; was=null; wasSeal=null; }

    void write(org.json.JSONObject row) throws org.json.JSONException {
        if(seal!=null) row.put("seal",seal.text()); if(!change.isEmpty()) row.put("change",change);
        if(was!=null) row.put("was",new org.json.JSONArray(java.util.Arrays.asList(was))); if(wasSeal!=null) row.put("wasSeal",wasSeal.text());
    }
    /** A seal that does not fit its figures is left out; `broken` counts them. */
    static Mark read(org.json.JSONObject row,String item,String[] cells,int[] broken) throws org.json.JSONException {
        Mark mark=new Mark(); mark.change=row.optString("change"); if(!mark.change.matches("|"+CHANGED+"|"+ADDED+"|"+GONE)) throw new org.json.JSONException("Change");
        org.json.JSONArray was=row.optJSONArray("was"); if(was!=null) { mark.was=new String[5]; for(int i=0;i<5;i++) { mark.was[i]=was.getString(i); if(mark.was[i].length()>300) throw new org.json.JSONException("Was"); if(i>1 && !mark.was[i].isEmpty()) new java.math.BigDecimal(mark.was[i]); } }
        if(mark.change.equals(CHANGED)!=(mark.was!=null)) throw new org.json.JSONException("Was");
        mark.seal=held(row.optString("seal"),item,cells,broken); if(mark.was!=null) mark.wasSeal=held(row.optString("wasSeal"),item,mark.was,broken);
        return mark;
    }
    private static Seal held(String text,String item,String[] cells,int[] broken) {
        if(text.isEmpty()) return null; Seal seal=Seal.read(text); if(seal!=null && seal.holds(item,cells)) return seal; broken[0]++; return null;
    }
}

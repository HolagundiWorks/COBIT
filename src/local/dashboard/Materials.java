package local.dashboard;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The materials of each trade with their specifications and common makes, from assets/materials.txt, and the lists a contractor makes of them. */
final class Materials {
    static final class Kind {
        final String key,name,unit,standard; final Map<String,List<String>> specs=new LinkedHashMap<>(); final List<String> makes;
        private Kind(String key,String name,String unit,String standard,List<String> makes) { this.key=key; this.name=name; this.unit=unit; this.standard=standard; this.makes=makes; }
    }
    static final class Trade { final String id,name; final List<Kind> kinds=new ArrayList<>(); private Trade(String id,String name) { this.id=id; this.name=name; } }
    /** One material asked for. `kind` is its key in the file, or empty if the contractor wrote it. */
    static final class Line {
        final String id,kind; String name="",unit="Nos",standard="",make="",model="",note=""; BigDecimal quantity; final Map<String,String> specs=new LinkedHashMap<>();
        Line(String id,String kind) { this.id=id; this.kind=kind; }
        /** Dia 12 mm, Grade Fe 500D, IS 1786 */
        String about() { List<String> all=new ArrayList<>(); for(Map.Entry<String,String> one:specs.entrySet()) if(!one.getValue().isEmpty()) all.add(one.getKey()+" "+one.getValue()); if(!standard.isEmpty()) all.add(standard); return String.join(", ",all); }
        String made() { return make+(make.isEmpty() || model.isEmpty()?"":", ")+model; }
    }
    static final class Sheet {
        final String id; final long created; String trade="",work="",client="",clientId="",number="",date=""; final List<Line> lines=new ArrayList<>();
        Sheet(String id,long created) { this.id=id; this.created=created; }
        Line line(String id) { for(Line line:lines) if(line.id.equals(id)) return line; return null; }
        String label() { return ("Material list "+number).trim(); }
    }
    static final String[][] FIELDS={{"work","Name of work"},{"client","Client"},{"number","List no."}};
    static final String NOTE="Makes are as stated or of equal quality, as approved by the client or their engineer.";

    final Map<String,Trade> trades=new LinkedHashMap<>(); private final Map<String,Kind> kinds=new LinkedHashMap<>();

    /** Throws if a line is not as the file says. */
    Materials(String text) {
        Trade trade=null;
        for(String line:text.split("\r?\n")) {
            if(line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] part=line.replaceFirst("^= ","").split("\\s*\\|\\s*",-1);
            if(line.startsWith("= ")) { trade=new Trade(part[0].trim(),part[1].trim()); trades.put(trade.id,trade); continue; }
            if(trade==null || part.length!=6 || part[2].isEmpty() || kinds.containsKey(part[0])) throw new IllegalArgumentException(line);
            Kind kind=new Kind(part[0],part[1],part[2],part[3],split(part[5],","));
            for(String spec:split(part[4],";")) { int colon=spec.indexOf(':'); if(colon<1) throw new IllegalArgumentException(line); kind.specs.put(spec.substring(0,colon).trim(),options(spec.substring(colon+1))); }
            trade.kinds.add(kind); kinds.put(kind.key,kind);
        }
    }
    private static List<String> split(String text,String at) { List<String> parts=new ArrayList<>(); for(String one:text.split(at)) if(!one.trim().isEmpty()) parts.add(one.trim()); return parts; }
    /** A comma between digits belongs to the number. */
    private static List<String> options(String text) { return split(text,",(?!\\d{3})"); }

    Kind kind(String key) { return kinds.get(key); }
    /** What this trade's work needs, ready to be filled in. A specification with one choice has it already. */
    Line line(String id,String key) {
        Kind kind=kinds.get(key); if(kind==null) return null; Line line=new Line(id,key); line.name=kind.name; line.unit=kind.unit; line.standard=kind.standard;
        for(Map.Entry<String,List<String>> spec:kind.specs.entrySet()) line.specs.put(spec.getKey(),spec.getValue().size()==1?spec.getValue().get(0):"");
        return line;
    }
    List<String> options(Line line,String spec) { Kind kind=kinds.get(line.kind); List<String> all=kind==null?null:spec.equals("Make")?kind.makes:kind.specs.get(spec); return all==null?new ArrayList<>():all; }
    /** The same material again, in another size. */
    static Line again(String id,Line from) { Line line=new Line(id,from.kind); line.name=from.name; line.unit=from.unit; line.standard=from.standard; line.make=from.make; line.specs.putAll(from.specs); return line; }
    static String figure(BigDecimal quantity) { return quantity==null?"":Cobit.money(quantity).replaceAll("\\.00$",""); }
}

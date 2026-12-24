package local.dashboard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The trades of a contractor. Each comes with version 0 of an item list: its usual items of work, without rates. They are in assets/items.txt. */
final class Trades {
    static final String ID="trade-",NOTE="With material, unless marked labour only. Rates are not filled in: make a new version and set your own.";

    static final class Trade {
        final String id; final Cobit.ItemList list;
        private Trade(String id,String name) { this.id=id; list=new Cobit.ItemList(ID+id,ID+id,0,0); list.name=name; }
    }

    final Map<String,Trade> all=new LinkedHashMap<>();

    /** Throws if a line is not as the file says. */
    Trades(String text) {
        Trade trade=null; java.util.Set<String> keys=new java.util.HashSet<>();
        for(String line:text.split("\r?\n")) {
            if(line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] part=line.replaceFirst("^= ","").split(" *\\| *",-1);
            if(line.startsWith("= ")) { trade=new Trade(part[0].trim(),part[1].trim()); all.put(trade.id,trade); continue; }
            if(trade==null || part.length!=3 || !keys.add(part[0]) || !Cobit.UNITS.containsKey(part[2])) throw new IllegalArgumentException(line);
            Cobit.Item item=new Cobit.Item(part[0]); item.name=part[1]; item.unit=part[2]; item.shape.fromName(item.unit,item.name); trade.list.items.add(item);
        }
    }

    static boolean is(String list) { return list!=null && list.startsWith(ID); }
    /** A copy, which can be changed without changing version 0. Null if there is no such trade. */
    Cobit.ItemList list(String id) {
        Trade trade=all.get(id.substring(ID.length())); if(trade==null) return null;
        Cobit.ItemList copy=new Cobit.ItemList(id,id,0,0); copy.name=trade.list.name; for(Cobit.Item item:trade.list.items) copy.items.add(item.copy());
        return copy;
    }
    /** The chosen ones in the order of the file; all of them until some are chosen. */
    List<Trade> chosen(String stored) {
        if(stored==null) return new ArrayList<>(all.values());
        List<String> ids=java.util.Arrays.asList(stored.split(",")); List<Trade> chosen=new ArrayList<>();
        for(Trade trade:all.values()) if(ids.contains(trade.id)) chosen.add(trade);
        return chosen;
    }
}

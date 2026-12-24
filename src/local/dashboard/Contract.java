package local.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A contract between the contractor and a client. It is edited in four levels, each apart from the others: the client
 * and the work, the rates, the materials, and the terms. Versions of one contract share a family.
 */
final class Contract {
    static final String[] LEVELS={"Client","Rates","Materials","Terms"};
    /** The stored name, and the title printed on it. */
    static final String[][] TYPES={{"civil","Civil Works Contract"},{"labour","Labour Contract"},{"item","Item Rate Contract"},{"material","With Material Contract"},{"unit","Unit Rate Contract"}};
    static String[] type(String name) { for(String[] type:TYPES) if(type[0].equals(name)) return type; return TYPES[0]; }
    /** The first level: the stored name and the one shown. The first three are the client's. */
    static final String[][] FIELDS={{"client","Client"},{"address","Client's address"},{"registration","Client's GSTIN or PAN"},{"work","Name of work"},{"site","Site address"},{"number","Contract no."},{"period","Time for completion"}};

    /** An item of work with its rate, and the quantity expected if there is one. */
    static final class Line {
        Cobit.Item item; BigDecimal quantity;
        Line(Cobit.Item item,BigDecimal quantity) { this.item=item; this.quantity=quantity; }
        BigDecimal amount() { return quantity==null || item.rate==null?null:quantity.setScale(Cobit.unit(item).decimals,RoundingMode.HALF_UP).multiply(item.rate).setScale(2,RoundingMode.HALF_UP); }
    }
    static final class Material {
        final String id; String name,grade; /** Who brings it to the site. */ boolean byClient;
        Material(String id,String name,String grade,boolean byClient) { this.id=id; this.name=name; this.grade=grade; this.byClient=byClient; }
        String by() { return byClient?"Client":"Contractor"; }
    }
    static final class Clause {
        final String id; String title,text;
        Clause(String id,String title,String text) { this.id=id; this.title=title; this.text=text; }
    }

    final String id,family; final int version; final long created;
    /** Off the value, in percent; null for none. */
    BigDecimal discount;
    /** The project code, the same in every version; see SiteBill. */ String code="";
    String type="civil",status="draft",date="",clientId="",from="";
    final Map<String,String> fields=new LinkedHashMap<>();
    final List<Line> lines=new ArrayList<>(); final List<Material> materials=new ArrayList<>(); final List<Clause> clauses=new ArrayList<>();

    Contract(String id,String family,int version,long created) { this.id=id; this.family=family; this.version=version; this.created=created; for(String[] field:FIELDS) fields.put(field[0],""); }
    String get(String field) { return fields.getOrDefault(field,""); }
    String label() { return ("Contract "+get("number")).trim()+" v"+version; }
    String title() { return get("work").isEmpty()?label():get("work"); }
    boolean locked() { return status.equals("final"); }
    Line line(String key) { for(Line line:lines) if(line.item.key.equals(key)) return line; return null; }

    /** What the quantities come to, less the discount; null when no line has a quantity and a rate. */
    Cobit.Total total() {
        Cobit.Total total=new Cobit.Total(); boolean any=false;
        for(Line line:lines) if(line.amount()!=null) { total.gross=total.gross.add(line.amount()); any=true; }
        return any?Cobit.less(total,discount):null;
    }
    /** The value to show, or nothing. */
    String value() { Cobit.Total total=total(); return total==null?"":"₹ "+Cobit.money(total.amount); }
    boolean quantities() { for(Line line:lines) if(line.quantity!=null) return true; return false; }

    /** A typed quantity; null when blank. */
    static BigDecimal quantity(String typed) {
        String text=typed.replaceAll("[,\\s]",""); if(text.isEmpty()) return null;
        if(!text.matches("\\d{1,9}(\\.\\d{0,3})?|\\.\\d{1,3}")) throw new IllegalArgumentException("A quantity is a number with up to three decimals");
        return new BigDecimal(text.endsWith(".")?text.substring(0,text.length()-1):text);
    }

    /** Items already here take the rate of the list, if it has one, and keep their quantity; the others are added. */
    void take(Cobit.ItemList list) {
        for(Cobit.Item item:list.items) { Line now=line(item.key); if(now==null) lines.add(new Line(item.copy(),null)); else if(item.rate!=null || now.item.rate==null) now.item=item.copy(); }
    }
    /** Copies all of `from` but its status, which starts as a draft. */
    void take(Contract from) {
        type=from.type; code=from.code; discount=from.discount; date=from.date; clientId=from.clientId; this.from=from.from; fields.putAll(from.fields);
        lines.clear(); for(Line line:from.lines) lines.add(new Line(line.item.copy(),line.quantity));
        materials.clear(); for(Material one:from.materials) materials.add(new Material(one.id,one.name,one.grade,one.byClient));
        clauses.clear(); for(Clause one:from.clauses) clauses.add(new Clause(one.id,one.title,one.text));
    }

    /** The levels in which this version differs from the one before it. */
    List<String> changes(Contract before) {
        List<String> changed=new ArrayList<>();
        for(int i=0;i<LEVELS.length;i++) if(!level(i).equals(before.level(i))) changed.add(LEVELS[i]);
        return changed;
    }
    private String level(int level) {
        StringBuilder text=new StringBuilder(); char end='\u0000';
        if(level==0) text.append(date).append(end).append(fields);
        if(level==1) text.append(Cobit.percent(discount)).append(end);
        if(level==1) for(Line line:lines) text.append(line.item.name).append(end).append(line.item.unit).append(end).append(line.item.shape.plain()?"":line.item.shape.toString()).append(line.item.rate==null?"":Cobit.money(line.item.rate)).append(end).append(line.quantity==null?"":line.quantity.stripTrailingZeros().toPlainString()).append(end);
        if(level==2) for(Material one:materials) text.append(one.name).append(end).append(one.grade).append(end).append(one.byClient).append(end);
        if(level==3) for(Clause one:clauses) text.append(one.title).append(end).append(one.text).append(end);
        return text.toString();
    }

    /** Fills in the materials and terms usual for this type. All of it can be edited; it is a draft and not legal advice. */
    void template(java.util.function.Supplier<String> ids) {
        boolean labour=type.equals("labour");
        String[][] usual=labour?new String[][]{{"Cement, sand and aggregate","As approved by the Client","c"},{"Reinforcement steel","As approved by the Client","c"},{"Bricks or blocks","As approved by the Client","c"},{"Water and electricity at site","","c"},{"Tools and tackle","Hand tools, in working order",""},{"Scaffolding and shuttering","As the work needs",""}}
            :new String[][]{{"Cement","OPC to IS 269 or PPC to IS 1489",""},{"Reinforcement steel","TMT bars, Fe 500D to IS 1786",""},{"Sand and coarse aggregate","To IS 383",""},{"Bricks","Burnt clay bricks to IS 1077",""},{"Scaffolding, shuttering and tools","As the work needs",""},{"Water and electricity at site","","c"}};
        materials.clear(); for(String[] one:usual) materials.add(new Material(ids.get(),one[0],one[1],one[2].equals("c")));

        String scope,rates,supply,measure="The work is measured jointly at site by both parties, by the method of IS 1200, and recorded with the date. Bills are prepared from these measurements.";
        switch(type) {
            case "labour":
                scope="The Contractor provides skilled and unskilled labour, supervision and tools to carry out the work named in this contract. The Client supplies the materials.";
                rates="The rates in the schedule are for labour only. They include wages, supervision, tools, and shifting of materials within the site, and stay firm until the work is complete.";
                supply="The Client delivers the materials to the site in time and in the quantity needed. The Contractor stores and uses them with care, and answers for wastage beyond what is normal in the trade."; break;
            case "item":
                scope="The Contractor carries out the items of work in the schedule, as shown in the drawings and as directed at site.";
                rates="Each item is paid at its own rate in the schedule, for the quantity actually done. The quantities stated are approximate and may go up or down without a change in the rates.";
                supply="Materials are supplied by the party named against each in the schedule of materials, and conform to the grade stated there."; break;
            case "material":
                scope="The Contractor supplies the materials, labour, tools and supervision needed to complete the work named in this contract.";
                rates="The rates in the schedule include materials, labour, transport, loading and unloading, wastage, tools and supervision. They stay firm until the work is complete.";
                supply="The Contractor supplies the materials assigned to them in the schedule of materials, new and of the grade stated there. The Client may ask for the maker's test certificate, and for samples before use."; break;
            case "unit":
                scope="The Contractor completes the work named in this contract at a fixed rate for each unit of measurement, such as a square foot of built-up area.";
                rates="Payment is the unit rate in the schedule multiplied by the units measured on completion. The rate covers everything needed to finish the work to the agreed specification.";
                measure="Units are measured jointly at site by both parties and recorded with the date. Built-up area is measured to the outer face of the external walls at each floor."; 
                supply="Materials are supplied by the party named against each in the schedule of materials, and conform to the grade stated there."; break;
            default:
                scope="The Contractor carries out the civil works named in this contract, including excavation, concrete, masonry, plaster and the related work in the schedule, as shown in the drawings.";
                rates="The rates in the schedule are for finished work, including labour, tools, scaffolding, shuttering, curing and supervision, and the materials the Contractor supplies. They stay firm until the work is complete.";
                supply="Materials are supplied by the party named against each in the schedule of materials, and conform to the grade stated there.";
        }
        String[][] terms={
            {"Scope of work",scope},
            {"Drawings and instructions","The work follows the drawings and specifications given by the Client or their architect or engineer. Where they differ, the Contractor asks before going ahead, and the later written instruction applies."},
            {"Rates",rates},
            {"Materials",supply},
            {"Measurement",measure},
            {"Payment","The Contractor submits running account bills for work done. The Client pays each within 15 days of receiving it, after checking the measurements. The final bill is paid within 30 days of completion."},
            {"Mobilisation advance","The Client pays an advance of 10% of the contract value on signing. It is recovered in equal parts from the running account bills."},
            {"Retention money","The Client keeps back 5% of each bill as retention money. It is released at the end of the defects liability period, less the cost of any defect not made good."},
            {"Time for completion","The Contractor completes the work in the time stated in this contract, counted from the day the site is handed over. Time lost through rain, late decisions, late payment or late supply by the Client is added to it."},
            {"Delay","For delay caused by the Contractor, the Client may deduct 0.5% of the value of the unfinished work for each week, up to 5% of the contract value."},
            {"Extra and changed work","Extra or changed work starts only after both parties agree on it and its rate in writing. Where the schedule has a similar item, its rate is the basis."},
            {"Quality","The work is done in a workmanlike manner, to the relevant Indian Standards and the National Building Code. Work that does not conform is redone at the Contractor's cost."},
            {"Labour and legal compliance","The Contractor follows the labour laws in force, including those on wages, working hours, provident fund, employees' insurance and the welfare of building workers, and employs no child labour."},
            {"Safety and insurance","The Contractor provides safety equipment, keeps the site safe, and insures the workers and the work against accidents. The Contractor answers for injury or damage caused by their negligence."},
            {"Water, electricity and storage","The Client provides water, electricity and a place to store materials at site, free of charge."},
            {"Taxes","The rates exclude GST and other applicable taxes, which are charged extra as the law requires. The Client deducts income tax at source where the law requires it, and gives the certificate."},
            {"Defects liability","The Contractor makes good, at their own cost, defects in their work that appear within 12 months of completion. Normal wear and damage by others are not included."},
            {"Termination","Either party may end this contract by 15 days' written notice if the other breaks it and does not put it right in that time. The work done until then is measured and paid for."},
            {"Events beyond control","Neither party is at fault for delay caused by flood, earthquake, fire, epidemic, strike, war or an order of the government. The time is extended by as long as the event lasts."},
            {"Disputes","The parties first try to settle a dispute by discussion. If that fails within 30 days, it goes to a sole arbitrator agreed by both, under the Arbitration and Conciliation Act, 1996. The courts at the place of the site have jurisdiction."}};
        clauses.clear(); for(String[] one:terms) clauses.add(new Clause(ids.get(),one[0],one[1]));
    }
}

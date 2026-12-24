package local.dashboard;

import java.util.ArrayList;
import java.util.List;

/** Finds the contract that measurements from the site belong to, and makes its bill of them. The rates are those of the contract here, never those in the file. */
final class SiteBill {
    private SiteBill() { }

    /** Its message is written for the user. */
    static final class No extends IllegalArgumentException { No(String message) { super(message); } }

    /** The rate list to send to the engineer. Throws, with a message for the user, unless the contract is finalised and priced. */
    static SiteFile rates(Contract contract,String contractor,long now) {
        if(!contract.locked()) throw new No("Finalise the contract first. The engineer measures by its final rate list.");
        if(contract.lines.isEmpty()) throw new No("This contract has no items of work yet.");
        int open=0; for(Contract.Line line:contract.lines) if(line.item.rate==null) open++;
        if(open>0) throw new No(open+(open==1?" item has":" items have")+" no rate. Set "+(open==1?"it":"them")+" in the contract first.");
        SiteFile file=new SiteFile(); file.made=now;
        String[][] of={{"id",contract.family},{"contract",contract.id},{"version",String.valueOf(contract.version)},{"code",contract.code},{"number",contract.get("number")},{"work",contract.get("work")},{"client",contract.get("client")},{"site",contract.get("site")},{"contractor",contractor}};
        for(String[] one:of) file.project.put(one[0],cut(one[1]));
        for(Contract.Line line:contract.lines) file.items.add(new SiteFile.Item(line.item.key,cut(line.item.name),line.item.unit,line.item.rate.toPlainString(),line.item.shape.copy()));
        return file;
    }

    private static String cut(String text) { return text.length()>300?text.substring(0,300):text; }

    /** The version whose rates apply: the one the engineer had, or the latest finalised one if that was deleted. Throws, with a message for the user, if the file is not for a project here. */
    static Contract contract(SiteFile file,List<Contract> all) {
        if(!file.measured()) throw new No("This is a rate list without measurements. The site engineer opens it, and sends it back measured.");
        String code=file.get("code"); List<Contract> versions=new ArrayList<>(); boolean known=false;
        for(Contract one:all) { if(one.family.equals(file.get("id"))) versions.add(one); known|=SiteFile.same(one.code,file.code); }
        if(versions.isEmpty()) throw new No(known?"You have a project "+SiteFile.plain(file.code)+" too, but these measurements were taken for another contractor's. They cannot be billed here.":"There is no project here that these measurements belong to. Their project code is "+code+".");
        Contract newest=versions.get(0),used=null;
        for(Contract one:versions) if(one.version>newest.version) newest=one;
        if(!SiteFile.same(newest.code,file.code)) throw new No("The project code entered at site, "+SiteFile.plain(file.code)+", is not that of this project, which is "+newest.code+".");
        for(Contract one:versions) if(one.id.equals(file.get("contract"))) used=one;
        if(used!=null && !used.locked()) throw new No(used.label()+" is no longer finalised. Finalise it again, so that its rates can be used.");
        if(used==null) for(Contract one:versions) if(one.locked() && (used==null || one.version>used.version)) used=one;
        if(used==null) throw new No("No version of this contract is finalised, so there are no agreed rates to use.");
        if(file.rows.isEmpty()) throw new No("There are no measurements in this file.");
        List<String> strange=new ArrayList<>(); java.util.Set<String> seen=new java.util.HashSet<>();
        for(SiteFile.Row row:file.rows) if(seen.add(row.key)) { SiteFile.Item item=file.item(row.key); Contract.Line line=used.line(row.key); if(line==null || !Cobit.unit(line.item.unit).name.equals(Cobit.unit(item.unit).name)) strange.add(item.name); }
        if(!strange.isEmpty()) throw new No("The work list does not match "+used.label()+": "+strange.get(0)+(strange.size()>1?" and "+(strange.size()-1)+" more":"")+(strange.size()==1?" is":" are")+" not in it with that unit.");
        for(SiteFile.Row row:file.rows) if(!row.mark.gone()) { Cobit.Item item=used.line(row.key).item; String broken=item.shape.broken(item.unit,item.name,row.cells);
            if(broken!=null) throw new No(broken+" of "+item.name+" is fixed at "+item.shape.about(item.unit,item.name,file.imperial)+" in "+used.label()+", but was measured otherwise."); }
        return used;
    }

    /** A finalised version made after the one used, or null. */
    static Contract newer(Contract used,List<Contract> all) {
        Contract newer=null; for(Contract one:all) if(one.family.equals(used.family) && one.locked() && one.version>(newer==null?used:newer).version) newer=one;
        return newer;
    }

    /** Puts the project, the rates and the measurements into the bill, in the order of the contract. */
    static void fill(Cobit.Book bill,Contract contract,SiteFile file) {
        bill.work=contract.get("work"); bill.client=contract.get("client"); bill.clientId=contract.clientId; bill.discount=contract.discount;
        measure(bill,contract,file);
    }
    /** Only the rates and measurements, for a bill made from an earlier copy of the same file. */
    static void measure(Cobit.Book bill,Contract contract,SiteFile file) {
        bill.rates=contract.label(); bill.list=""; bill.sheet=file.sheet; bill.from=contract.code+(file.name.isEmpty()?"":", "+file.name); java.util.Map<String,Integer> rounds=new java.util.HashMap<>(); for(Cobit.Entry entry:bill.entries) rounds.put(entry.item.key,entry.item.round); bill.entries.clear();
        for(Contract.Line line:contract.lines) {
            List<SiteFile.Row> rows=file.rows(line.item.key); if(rows.isEmpty()) continue;
            Cobit.Entry entry=new Cobit.Entry(line.item.copy()); entry.item.round=rounds.getOrDefault(line.item.key,0); for(SiteFile.Row row:rows) { Cobit.Row one=new Cobit.Row(row.id,row.cells.clone()); one.mark=row.mark.copy(); entry.rows.add(one); } bill.entries.add(entry);
        }
    }

    /** P, the financial year, and a number: P26001. Another contractor's first project has the same one, which is why the file carries more than the code. */
    static String code(String date,List<Contract> all) {
        String year=Cobit.year(date); String start="P"+(year.length()<4?"00":year.substring(2,4)); int last=0;
        for(Contract one:all) if(one.code.matches(start+"\\d{3,6}")) last=Math.max(last,Integer.parseInt(one.code.substring(start.length())));
        return start+String.format(java.util.Locale.ROOT,"%03d",last+1);
    }
}

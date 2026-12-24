package local.dashboard;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.LinearLayout.LayoutParams;
import android.widget.TextView;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;

/** The contracts on the phone. One is edited a level at a time: the client, the rates, the materials or the terms. */
final class ContractPages {
    private final CobitView view;
    private final CobitStore store;
    /** The contract on show, and its level. */
    String open; int level;

    ContractPages(CobitView view) { this.view=view; store=view.store; }

    /** The latest version of each. */
    void list(LinearLayout body) {
        List<Contract> contracts=store.contracts(); String family="";
        if(contracts.isEmpty()) view.none(body,"No contracts yet. Choose a type, and the usual materials and terms are filled in for you to edit.");
        for(Contract one:contracts) {
            if(one.family.equals(family)) continue;
            family=one.family;
            view.line(body,one.title(),about(one),one.value(),"",one.status,()->{ open=one.id; level=0; view.refresh(); });
        }
    }
    private static String about(Contract one) { return one.label()+"  ·  "+one.code+"  ·  "+Contract.type(one.type)[1]+"  ·  "+BillPdf.day(one.date)+(one.get("client").isEmpty()?"":"  ·  "+one.get("client")); }

    /** Asks for the type and makes one, from an estimate if its id is given. */
    void make(String estimate) {
        String[] names=new String[Contract.TYPES.length]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<names.length;i++) {
            String[] type=Contract.TYPES[i]; names[i]=type[1];
            actions[i]=()->{ String id=store.addContract(type[0],estimate).id; level=0; view.showContract(id); if(estimate.isEmpty()) work(); else Md.toast(view,"Made from the estimate, which stays as it is"); };
        }
        view.menu("Type of contract",names,actions);
    }

    /** False if none is open. */
    boolean show() {
        Contract contract=open==null?null:store.contract(open);
        if(contract==null) { open=null; return false; }
        List<String> changes=store.changes(contract); List<Contract> versions=store.versions(contract.family);
        LinearLayout header=view.heading(contract.title(),about(contract)+(changes==null || changes.isEmpty()?"":"  ·  changes "+String.join(", ",changes).toLowerCase(java.util.Locale.ROOT)),()->{ level=0; view.refresh(); });
        LinearLayout strip=view.strip();
        if(versions.size()>1) strip.addView(view.action("v"+contract.version+" of "+versions.get(0).version,Md.PRIMARY,()->{
            String[] names=new String[versions.size()]; Runnable[] actions=new Runnable[names.length];
            for(int i=0;i<names.length;i++) { Contract one=versions.get(i); names[i]="Version "+one.version+"  ·  "+Cobit.status(one.status)[1]; actions[i]=()->{ open=one.id; view.refresh(); }; }
            view.menu("Versions",names,actions);
        }),new LayoutParams(-2,view.dp(40)));
        strip.addView(view.action("New version",Md.PRIMARY,()->next(contract)),new LayoutParams(-2,view.dp(40))); strip.addView(new View(view.activity),new LayoutParams(0,1,1));
        view.stamp(strip,contract.status,()->view.status(to->store.setContractStatus(contract.id,to)));
        header.addView(view.icon("ic_share","Share PDF",Md.PRIMARY,()->{ Contract now=store.contract(contract.id); if(now!=null) view.send(BillPdf.fileName(now),BillPdf.of(now,store)); }),new LayoutParams(view.dp(40),view.dp(40)));
        header.addView(view.icon("ic_more","More",Md.ON_SURFACE_VARIANT,()->view.menu(contract.title(),new String[]{"Send rate list to the site","Make a material list","Edit client","Edit work","Delete this version"},()->rateList(contract.id),()->view.materials().make(contract),()->locked(contract,this::client),()->locked(contract,this::work),
            ()->Popup.confirm(view.activity,"Delete "+contract.label()+"?","Other versions stay. It cannot be brought back.","Keep","Delete",()->{ open=null; store.deleteContract(contract.id); }))),new LayoutParams(view.dp(40),view.dp(40)));

        String[] names=new String[Contract.LEVELS.length]; for(int i=0;i<names.length;i++) names[i]=(i+1)+"  "+Contract.LEVELS[i];
        view.strip().addView(view.choice(names,level,at->{ level=at; view.refresh(); }),new LayoutParams(-2,-1));
        LinearLayout levels=view.strip();
        if(!contract.locked()) {
            if(level==0) { levels.addView(view.action("Choose client",Md.PRIMARY,this::pick),new LayoutParams(-2,-1)); }
            if(level==1) { levels.addView(view.action("Discount",Md.PRIMARY,()->{ Contract now=store.contract(open); if(now==null) return; Cobit.Total total=now.total();
                DiscountEditor.show(view.activity,total==null?BigDecimal.ZERO:total.gross,now.discount,typed->edit(c->c.discount=Cobit.percent(typed))); }),new LayoutParams(-2,-1)); levels.addView(view.action("Take rates",Md.PRIMARY,this::take),new LayoutParams(-2,-1)); levels.addView(view.action("Add item",Md.PRIMARY,()->line(contract.lines.size()+1,null)),new LayoutParams(-2,-1)); }
            if(level==2) levels.addView(view.action("Add material",Md.PRIMARY,()->material(null)),new LayoutParams(-2,-1));
            if(level==3) levels.addView(view.action("Add clause",Md.PRIMARY,()->clause(contract.clauses.size()+1,null)),new LayoutParams(-2,-1));
        } else { TextView note=view.label("Finalised. Make a new version to change it.",Type.CAPTION,Md.SUCCESS,500); note.setPadding(view.dp(4),0,0,0); CobitView.most(note,2); levels.addView(note,new LayoutParams(0,-1,1)); levels.addView(view.action("Send rate list",Md.PRIMARY,()->rateList(contract.id)),new LayoutParams(-2,-1)); }
        LinearLayout body=view.column();
        if(level==0) parties(body,contract); if(level==1) lines(body,contract); if(level==2) materials(body,contract); if(level==3) clauses(body,contract);
        if(level!=1) view.addPage(view.surface(body));
        return true;
    }

    /** For the engineer, who measures by it and sends it back with the measurements. */
    private void rateList(String id) {
        Contract contract=store.contract(id); if(contract==null) return;
        try { SiteFile file=SiteBill.rates(contract,store.profile().get("name"),System.currentTimeMillis()); view.send(file,contract); }
        catch(IllegalArgumentException no) { Popup.show(view.activity,"Not ready to send",Popup.text(view.activity,no.getMessage(),Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close")); }
    }

    private void next(Contract contract) {
        Contract next=store.nextVersion(contract.id); if(next==null) return;
        open=next.id; view.refresh(); Md.toast(view,next.label()+" made. "+contract.label()+" stays as it is.");
    }
    private void locked(Contract contract,Runnable go) { if(contract.locked()) Md.toast(view,"It is finalised. Make a new version to change it."); else go.run(); }
    private void edit(Consumer<Contract> change) { try { store.editContract(open,change); } catch(Cobit.Finalised locked) { Md.toast(view,locked.getMessage()); } }

    // Level 1: the client and the work

    private void parties(LinearLayout body,Contract contract) {
        for(int i=0;i<Contract.FIELDS.length;i++) {
            String value=contract.get(Contract.FIELDS[i][0]); boolean theirs=i<3;
            view.field(body,Contract.FIELDS[i][1],value,()->locked(contract,theirs?this::client:this::work));
        }
        view.field(body,"Date",BillPdf.day(contract.date),()->locked(contract,this::date));
        view.field(body,"Project code",contract.code,()->Md.toast(view,"The site engineer enters this code with the measurements"));
        if(!contract.from.isEmpty()) view.field(body,"Made from",contract.from,()->{});
    }
    private void pick() { view.clients().choose(client->edit(c->c.fields.put("client",client.get("name")))); }
    private void client() { fields("Client",0,3,null); }
    private void work() { fields("Work",3,Contract.FIELDS.length,this::date); }
    private void fields(String title,int from,int to,Runnable then) {
        Contract contract=store.contract(open); if(contract==null) return;
        String[] names=new String[to-from],values=new String[to-from]; for(int i=from;i<to;i++) { names[i-from]=Contract.FIELDS[i][1]; values[i-from]=contract.get(Contract.FIELDS[i][0]); }
        FormEditor.show(view.activity,title,names,values,typed->{ edit(c->{ for(int i=from;i<to;i++) c.fields.put(Contract.FIELDS[i][0],typed[i-from]); }); if(then!=null) then.run(); });
    }
    private void date() {
        Contract contract=store.contract(open); if(contract==null) return;
        java.time.LocalDate day; try { day=java.time.LocalDate.parse(contract.date); } catch(RuntimeException none) { day=java.time.LocalDate.now(); }
        DateTimePopup.date(view.activity,day,picked->edit(c->c.date=picked.toString()));
    }

    // Level 2: the rates

    private void lines(LinearLayout body,Contract contract) {
        view.addView(view.rule(),new LayoutParams(-1,view.dp(1)));
        if(contract.lines.isEmpty()) view.none(body,"No rates yet. Take them from an item list, or add an item.");
        for(int i=0;i<contract.lines.size();i++) {
            Contract.Line line=contract.lines.get(i); int number=i+1; BigDecimal amount=line.amount();
            String unit=line.item.unit,rate=line.item.rate==null?"no rate set":"₹ "+Cobit.money(line.item.rate);
            LinearLayout row=view.item(String.valueOf(number),line.item.name,line.quantity==null?"per "+unit:Cobit.figure(line.quantity,Cobit.unit(line.item))+" "+unit+(amount==null?"":"  at  "+rate),amount==null?rate:"₹ "+Cobit.money(amount),"",line.item.rate==null?Md.ERROR:Md.ON_SURFACE,true);
            view.pressed(row,()->locked(contract,()->line(number,line))); body.addView(row,new LayoutParams(-1,-2)); body.addView(view.rule(),new LayoutParams(-1,view.dp(1)));
        }
        view.addView(view.scroll(body),new LayoutParams(-1,0,1)); view.addView(view.rule(),new LayoutParams(-1,view.dp(1)));
        Cobit.Total total=contract.total();
        if(total!=null) view.foot("Value of these quantities",contract.value(),"GST and other taxes are not included",false,contract.discount==null?"":"₹ "+Cobit.money(total.gross)+" less "+Cobit.percent(contract.discount)+"%",null);
        else { TextView note=view.label("GST and other taxes are not included",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); note.setPadding(view.dp(4),view.dp(10),0,view.dp(10)); view.addView(note); }
    }
    private void line(int number,Contract.Line line) {
        Cobit.Item item=line==null?new Cobit.Item(CobitStore.id()):line.item; BigDecimal[] quantity={null};
        ItemEditor.show(view.activity,number,line==null,item,line==null?null:line.quantity,new ItemEditor.Result() {
            @Override public void quantity(BigDecimal typed) { quantity[0]=typed; }
            @Override public void save(Cobit.Item saved,boolean another) {
                edit(c->{ Contract.Line now=c.line(saved.key); if(now==null) c.lines.add(new Contract.Line(saved,quantity[0])); else { now.item=saved; now.quantity=quantity[0]; } });
                if(another) line(line==null?number+1:store.contract(open).lines.size()+1,null);
            }
            @Override public void delete() { edit(c->c.lines.removeIf(one->one.item.key.equals(item.key))); }
        });
    }
    private void take() {
        LinearLayout body=view.column(); Dialog[] page={null}; List<Cobit.ItemList> lists=store.lists();
        if(lists.isEmpty()) view.none(body,"No item lists yet. Make one under Lists first.");
        for(Cobit.ItemList one:lists) view.line(body,one.title(),"",CobitView.count(one),"",()->{ page[0].dismiss(); edit(c->c.take(one)); });
        page[0]=Popup.page(view.activity,"Take rates from",view.plainScroll(view.surface(body)),Popup.close("Close"));
    }

    // Level 3: the materials

    private void materials(LinearLayout body,Contract contract) {
        if(contract.materials.isEmpty()) view.none(body,"No materials");
        for(int i=0;i<contract.materials.size();i++) {
            Contract.Material one=contract.materials.get(i); if(i>0) body.addView(view.rule(),new LayoutParams(-1,view.dp(1)));
            LinearLayout row=view.item(String.valueOf(i+1),one.name,one.grade,"","",Md.PRIMARY,true); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(view.dp(10),view.dp(8),view.dp(4),view.dp(8));
            view.pressed(row,()->locked(contract,()->material(one)));
            TextView by=view.action(one.by(),Md.PRIMARY,()->locked(contract,()->edit(c->{ for(Contract.Material now:c.materials) if(now.id.equals(one.id)) now.byClient=!now.byClient; }))); by.setContentDescription("Supplied by "+one.by()+". Change");
            row.addView(by,new LayoutParams(-2,view.dp(40))); body.addView(row,new LayoutParams(-1,-2));
        }
    }
    private void material(Contract.Material one) {
        FormEditor.show(view.activity,one==null?"New material":"Edit material",new String[]{one==null?"Material":"Material, empty to remove it","Grade or specification"},one==null?new String[]{"",""}:new String[]{one.name,one.grade},typed->edit(c->{
            if(one==null) { if(!typed[0].isEmpty()) c.materials.add(new Contract.Material(CobitStore.id(),typed[0],typed[1],false)); return; }
            if(typed[0].isEmpty()) c.materials.removeIf(now->now.id.equals(one.id));
            for(Contract.Material now:c.materials) if(now.id.equals(one.id)) { now.name=typed[0]; now.grade=typed[1]; }
        }));
    }

    // Level 4: the terms

    private void clauses(LinearLayout body,Contract contract) {
        if(contract.clauses.isEmpty()) view.none(body,"No terms");
        for(int i=0;i<contract.clauses.size();i++) { Contract.Clause one=contract.clauses.get(i); int number=i+1; view.line(body,number+".  "+one.title,one.text,"","",()->locked(contract,()->clause(number,one))); }
    }
    private void clause(int number,Contract.Clause one) {
        FormEditor.show(view.activity,"Clause "+number,new String[]{one==null?"Heading":"Heading, empty to remove it","Text"},one==null?new String[]{"",""}:new String[]{one.title,one.text},true,null,null,typed->edit(c->{
            boolean empty=typed[0].isEmpty() && typed[1].isEmpty();
            if(one==null) { if(!empty) c.clauses.add(new Contract.Clause(CobitStore.id(),typed[0],typed[1])); return; }
            if(empty) c.clauses.removeIf(now->now.id.equals(one.id));
            for(Contract.Clause now:c.clauses) if(now.id.equals(one.id)) { now.title=typed[0]; now.text=typed[1]; }
        }));
    }
}

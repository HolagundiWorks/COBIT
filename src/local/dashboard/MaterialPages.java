package local.dashboard;

import android.app.Dialog;
import android.widget.LinearLayout;
import android.widget.LinearLayout.LayoutParams;
import android.widget.TextView;

import com.google.android.material.checkbox.MaterialCheckBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Lists of the materials a job needs, chosen by trade, for the client or their engineer. */
final class MaterialPages {
    private final CobitView view; private final CobitStore store;
    /** The list on show. */
    String open;

    MaterialPages(CobitView view) { this.view=view; store=view.store; }

    void list(LinearLayout body) {
        List<Materials.Sheet> sheets=store.sheets();
        if(sheets.isEmpty()) body.addView(Popup.empty(view.activity,"ic_list","No material lists yet","Choose a trade, tick what the work needs, and add sizes, grades and makes."));
        for(Materials.Sheet one:sheets) view.line(body,one.work.isEmpty()?one.label():one.work,about(one),count(one),"",()->{ open=one.id; view.refresh(); });
    }
    private static String count(Materials.Sheet one) { return one.lines.size()+(one.lines.size()==1?" item":" items"); }
    private static String about(Materials.Sheet one) { return one.label()+(one.trade.isEmpty()?"":"  ·  "+one.trade)+"  ·  "+BillPdf.day(one.date)+(one.client.isEmpty()?"":"  ·  "+one.client); }

    /** Asks for the trade, and then for its materials. With a contract, its work and client go along. */
    void make(Contract contract) {
        trade(chosen->{ Materials.Sheet sheet=store.addSheet(contract); open=sheet.id; view.showMaterials(sheet.id); tick(chosen); });
    }
    private void trade(Consumer<Materials.Trade> then) {
        List<Materials.Trade> all=new ArrayList<>(store.materials.trades.values()); String[] names=new String[all.size()]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<names.length;i++) { Materials.Trade one=all.get(i); names[i]=one.name; actions[i]=()->then.accept(one); }
        view.menu("Materials of which trade?",names,actions);
    }
    private void tick(Materials.Trade trade) {
        LinearLayout body=view.column(); List<String> ticked=new ArrayList<>();
        for(Materials.Kind kind:trade.kinds) {
            if(body.getChildCount()>0) body.addView(view.rule(),new LayoutParams(-1,view.dp(1)));
            MaterialCheckBox box=new MaterialCheckBox(view.activity); box.setText(kind.name); box.setTextSize(Type.HEADER); Md.face(box,500); box.setTextColor(Md.ON_SURFACE); box.setPadding(view.dp(8),0,0,0);
            box.setButtonTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.ON_SURFACE_VARIANT}));
            box.setOnCheckedChangeListener((changed,on)->{ if(on) ticked.add(kind.key); else ticked.remove(kind.key); });
            LinearLayout line=view.row(); line.setPadding(view.dp(4),0,view.dp(Md.PAD),0); line.addView(box,new LayoutParams(0,-1,1)); line.addView(view.label(kind.standard,Type.CAPTION,Md.ON_SURFACE_VARIANT,400)); body.addView(line,new LayoutParams(-1,view.dp(Md.TOUCH)));
        }
        String id=open;
        Popup.page(view.activity,trade.name,view.plainScroll(view.surface(body)),Popup.close("Cancel"),Popup.run("Add",Popup.FILLED,()->store.editSheet(id,sheet->{
            for(Materials.Kind kind:trade.kinds) if(ticked.contains(kind.key)) sheet.lines.add(store.materials.line(CobitStore.id(),kind.key));
            if(!ticked.isEmpty() && !sheet.trade.contains(trade.name)) sheet.trade+=(sheet.trade.isEmpty()?"":", ")+trade.name;
        })));
    }

    /** False if none is open. */
    boolean show() {
        Materials.Sheet sheet=open==null?null:store.sheet(open);
        if(sheet==null) { open=null; return false; }
        LinearLayout header=view.heading(sheet.work.isEmpty()?sheet.label():sheet.work,about(sheet),this::details);
        header.addView(view.icon("ic_share","Share PDF",Md.PRIMARY,()->{ if(sheet.lines.isEmpty()) Md.toast(view,"There are no materials in it yet"); else view.send(BillPdf.fileName(sheet),BillPdf.of(sheet,store)); }),new LayoutParams(view.dp(Md.TOUCH),view.dp(Md.TOUCH)));
        header.addView(view.icon("ic_more","More",Md.ON_SURFACE_VARIANT,()->view.menu(sheet.label(),new String[]{"Edit details","Delete list"},this::details,
            ()->Popup.confirm(view.activity,"Delete this material list?","It cannot be brought back.","Keep","Delete",()->{ open=null; store.deleteSheet(sheet.id); }))),new LayoutParams(view.dp(Md.TOUCH),view.dp(Md.TOUCH)));
        LinearLayout strip=view.strip(); strip.addView(view.action("Add from a trade",Md.PRIMARY,()->trade(this::tick)),new LayoutParams(-2,view.dp(Md.TOUCH)));
        strip.addView(view.action("Add another",Md.PRIMARY,()->FormEditor.show(view.activity,"Material",new String[]{"Material","Unit","Specification"},new String[]{"","Nos",""},typed->{ if(!typed[0].isEmpty()) store.editSheet(sheet.id,s->{ Materials.Line line=new Materials.Line(CobitStore.id(),""); line.name=typed[0]; line.unit=typed[1].isEmpty()?"Nos":typed[1]; line.specs.put("",typed[2]); s.lines.add(line); }); })),new LayoutParams(-2,view.dp(Md.TOUCH)));
        LinearLayout body=view.column(); if(sheet.lines.isEmpty()) view.none(body,"Nothing in it yet");
        for(int i=0;i<sheet.lines.size();i++) {
            Materials.Line one=sheet.lines.get(i); if(i>0) body.addView(view.rule(),new LayoutParams(-1,view.dp(1))); String made=one.made();
            LinearLayout line=view.item(String.valueOf(i+1),one.name,one.about(),one.quantity==null?"Quantity":Materials.figure(one.quantity)+" "+one.unit,"",one.quantity==null?Md.OUTLINE:Md.ON_SURFACE,true); line.setPadding(view.dp(Md.PAD),view.dp(12),view.dp(Md.PAD),view.dp(12));
            TextView make=view.label(made.isEmpty()?"No make chosen":made,Type.BODY,made.isEmpty()?Md.OUTLINE:Md.PRIMARY,400); make.setPadding(0,view.dp(4),0,0); CobitView.most(make,2); ((LinearLayout)line.getChildAt(1)).addView(make);
            view.pressed(line,()->line(sheet.id,one.id)); body.addView(line,new LayoutParams(-1,-2));
        }
        view.addPage(view.surface(body));
        return true;
    }
    private void details() {
        Materials.Sheet sheet=store.sheet(open); if(sheet==null) return;
        FormEditor.show(view.activity,"Material list",new String[]{"Name of work","Client","List no."},new String[]{sheet.work,sheet.client,sheet.number},false,"Choose client",fields->view.clients().choose(client->fields[1].setText(client.get("name"))),typed->store.editSheet(sheet.id,s->{ s.work=typed[0]; s.client=typed[1]; s.number=typed[2]; }));
    }

    /** One material: each specification a tap away from its usual values. */
    private void line(String id,String lineId) {
        Materials.Sheet sheet=store.sheet(id); Materials.Line one=sheet==null?null:sheet.line(lineId); if(one==null) return;
        LinearLayout body=view.column(); Dialog[] page={null};
        Consumer<Consumer<Materials.Line>> edit=change->{ store.editSheet(id,s->{ Materials.Line now=s.line(lineId); if(now!=null) change.accept(now); }); page[0].dismiss(); line(id,lineId); };
        view.field(body,"Quantity, "+one.unit,Materials.figure(one.quantity),()->MeasureEditor.sizes(view.activity,one.name,false,new String[]{"",one.quantity==null?"":one.quantity.stripTrailingZeros().toPlainString(),"","",""},null,"Quantity, "+one.unit,cells->{
            java.math.BigDecimal typed=Measurement.count(cells[1]); if(typed!=null && typed.signum()<0) { Md.toast(view,"A quantity cannot be below zero"); return; } edit.accept(now->now.quantity=typed==null || typed.signum()==0?null:typed.setScale(2,java.math.RoundingMode.HALF_UP)); }));
        for(String spec:one.specs.keySet()) view.field(body,spec.isEmpty()?"Specification":spec,one.specs.get(spec),()->choose(spec.isEmpty()?"Specification":spec,store.materials.options(one,spec),one.specs.get(spec),typed->edit.accept(now->now.specs.put(spec,typed))));
        view.field(body,"Make",one.make,()->choose("Make",store.materials.options(one,"Make"),one.make,typed->edit.accept(now->now.make=typed)));
        view.field(body,"Model or product",one.model,()->type("Model or product",one.model,typed->edit.accept(now->now.model=typed)));
        view.field(body,"Remarks",one.note,()->type("Remarks",one.note,typed->edit.accept(now->now.note=typed)));
        if(!one.standard.isEmpty()) view.field(body,"Indian Standard",one.standard,()->{});
        page[0]=Popup.page(view.activity,one.name,view.plainScroll(view.surface(body)),Popup.close("Done"),Popup.run("Remove",Popup.TONAL,()->store.editSheet(id,s->s.lines.removeIf(now->now.id.equals(lineId)))),
            Popup.run("Another size",Popup.TONAL,()->{ String made=CobitStore.id(); store.editSheet(id,s->{ Materials.Line now=s.line(lineId); if(now!=null) s.lines.add(s.lines.indexOf(now)+1,Materials.again(made,now)); }); line(id,made); }));
    }
    private void choose(String name,List<String> options,String now,Consumer<String> then) {
        if(options.isEmpty()) { type(name,now,then); return; }
        String[] names=new String[options.size()+(now.isEmpty()?1:2)]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<options.size();i++) { String one=options.get(i); names[i]=one; actions[i]=()->then.accept(one); }
        names[options.size()]="Type another"; actions[options.size()]=()->type(name,now,then); if(!now.isEmpty()) { names[names.length-1]="Leave empty"; actions[names.length-1]=()->then.accept(""); }
        view.menu(name,names,actions);
    }
    private void type(String name,String now,Consumer<String> then) { FormEditor.show(view.activity,name,new String[]{name},new String[]{now},typed->then.accept(typed[0])); }
}

package local.dashboard;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.divider.MaterialDivider;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/** COBIT's screens on the phone: four lists and what is under More, and one bill, list, contract or client opened over them. */
final class CobitView extends LinearLayout {
    static final int PICTURE=7, BACKUP=8, DRIVE=9;
    /** The first five are in the bar at the foot; the others are reached from the fifth. */
    private enum Tab { BILLS, ESTIMATES, CONTRACTS, LISTS, MORE, CLIENTS, PROFILE, SETTINGS, PC }
    final Activity activity;
    final CobitStore store;
    private final Runnable changed=this::refresh;
    private Tab tab=Tab.BILLS;
    private String book,list;
    private final ContractPages contracts; private final ClientPages clients;
    /** The amounts are showing rather than the measurements. */
    private boolean amounts;
    private ScrollView scroll;
    private BottomNavigationView bar;
    /** The financial year on show; null for the latest there is, empty for all. */
    private String year;

    CobitView(Activity activity) {
        super(activity);
        this.activity=activity; store=CobitStore.of(activity); contracts=new ContractPages(this); clients=new ClientPages(this);
        setOrientation(VERTICAL); setBackgroundColor(Md.SURFACE); setPadding(dp(Md.MARGIN),0,dp(Md.MARGIN),0);
        refresh();
    }

    void started(boolean on) {
        if(on) { store.watch(changed); CobitService.watcher=changed; refresh(); }
        else { store.leave(changed); CobitService.watcher=()->{}; }
    }

    /** False if there was nothing to leave. */
    boolean back() {
        if(book==null && list==null && contracts.open==null && clients.open==null) {
            if(tab.compareTo(Tab.MORE)<=0) return false;
            go(Tab.MORE); return true;
        }
        // A document opened from its client goes back there.
        if(clients.open!=null && (book!=null || contracts.open!=null)) { book=null; contracts.open=null; } else shut();
        refresh(); return true;
    }

    private void go(Tab to) {
        tab=to; shut(); refresh();
        if(bar!=null) bar.getMenu().getItem(Math.min(to.ordinal(),Tab.MORE.ordinal())).setChecked(true);
    }
    private void shut() { book=null; list=null; contracts.open=null; clients.open=null; }
    void showContract(String id) { contracts.open=id; refresh(); }
    ClientPages clients() { return clients; }
    void showBill(String id) { book=id; amounts=false; refresh(); }

    // What both the phone and the PC's page do to a bill or a list

    static void add(Cobit.Book book,Cobit.ItemList list,Cobit.Item item) {
        if(book.entry(item.key)==null) book.entries.add(new Cobit.Entry(item.copy()));
        if(book.list.isEmpty()) { book.list=list.id; book.rates=list.title(); }
    }
    static void put(Cobit.ItemList list,Cobit.Item item) {
        for(int i=0;i<list.items.size();i++) if(list.items.get(i).key.equals(item.key)) { list.items.set(i,item); return; }
        list.items.add(item);
    }

    /** Draws the page again, at the place it was scrolled to. */
    void refresh() {
        int at=scroll==null?0:scroll.getScrollY();
        Object was=shown;
        removeAllViews(); scroll=null;
        Cobit.Book open=book==null?null:store.book(book); Cobit.ItemList items=list==null?null:store.list(list);
        if(open!=null) { shown=book+amounts; showBook(open); }
        else if(items!=null) { shown=list; showList(items); }
        else if(contracts.show()) shown=contracts.open+contracts.level;
        else if(clients.show()) shown=clients.open;
        else { shut(); shown=tab; showTab(); }
        if(scroll!=null && shown.equals(was)) { ScrollView now=scroll; now.post(()->now.scrollTo(0,at)); }
    }
    private Object shown="";

    // The pages

    private void showTab() {
        CobitWeb web=CobitService.running(); LinearLayout header=row(); boolean under=tab.compareTo(Tab.MORE)>0,estimates=tab==Tab.ESTIMATES;
        List<Cobit.Book> books=store.books(); books.removeIf(one->Cobit.estimate(one)!=estimates);
        List<String> years=Cobit.years(books); String chosen=year!=null && (year.isEmpty() || years.contains(year))?year:years.isEmpty()?"":years.get(0);
        if(!under) {
            LinearLayout brand=row(); brand.setPadding(dp(4),0,0,0);
            ImageView logo=new ImageView(activity); logo.setImageDrawable(CobitBrand.LOGO.drawable(dp(19),CobitBrand.ACCENT)); logo.setContentDescription("COBIT"); brand.addView(logo,new LayoutParams(-2,-2));
            brand.addView(new View(activity),new LayoutParams(0,1,1));
            if((tab==Tab.BILLS || estimates) && !years.isEmpty()) brand.addView(action(chosen.isEmpty()?"All years":"FY "+chosen,Md.PRIMARY,()->years(years)),new LayoutParams(-2,dp(40)));
            addView(brand,new LayoutParams(-1,dp(Md.BAR)));
        } else header.addView(icon("ic_back","Back",Md.ON_SURFACE,this::back),new LayoutParams(dp(40),dp(40)));
        String[] names={"Bills","Estimates","Contracts","Item lists","More","Clients","Contractor","Settings","Use on PC"};
        header.addView(label(names[tab.ordinal()],Type.HEADLINE,Md.ON_SURFACE,400),new LayoutParams(0,-1,1));
        if(tab==Tab.BILLS || estimates) header.addView(solid(estimates?"New estimate":"New bill",()->{ year=null; book=store.addBook(estimates).id; amounts=false; refresh(); details(); }),new LayoutParams(-2,dp(36)));
        if(tab==Tab.CONTRACTS) header.addView(solid("New contract",()->contracts.make("")),new LayoutParams(-2,dp(36)));
        if(tab==Tab.CLIENTS) header.addView(solid("New client",()->clients.edit("",null)),new LayoutParams(-2,dp(36)));
        if(tab==Tab.LISTS) header.addView(solid("New list",()->{ list=store.addList().id; refresh(); rename(); }),new LayoutParams(-2,dp(36)));
        if(tab==Tab.PROFILE) header.addView(solid("Edit",this::editProfile),new LayoutParams(-2,dp(36)));
        if(tab==Tab.PC) header.addView(solid(web==null?"Start":"Stop",()->{
            if(web!=null) CobitService.stop(activity);
            else if(CobitWeb.address()==null) Md.toast(this,"This phone is not on Wi-Fi");
            else CobitService.start(activity);
        }),new LayoutParams(-2,dp(36)));
        header.setPadding(under?0:dp(4),0,0,0);
        addView(header,new LayoutParams(-1,dp(Md.BAR))); addView(new View(activity),new LayoutParams(1,dp(4)));
        if(tab==Tab.PC) { showPc(web); return; }
        if(tab==Tab.PROFILE) { showProfile(); return; }
        if(tab==Tab.SETTINGS) { showSettings(); return; }
        if(tab==Tab.MORE) { showMore(web); return; }
        LinearLayout body=column();
        if(tab==Tab.CONTRACTS) contracts.list(body); else if(tab==Tab.CLIENTS) clients.list(body);
        else if(tab==Tab.BILLS || estimates) {
            if(books.isEmpty() && estimates) none(body,"No estimates yet. One can be turned into a bill when the work starts.");
            else if(books.isEmpty()) none(body,store.lists().isEmpty()?"No bills yet. Start with an item list, which holds your items of work and their rates.":"No bills yet");
            for(Cobit.Book one:books) {
                if(!chosen.isEmpty() && !Cobit.year(one.date).equals(chosen)) continue;
                Cobit.Total total=Cobit.total(one);
                line(body,one.work.isEmpty()?Cobit.label(one):one.work,about(one),"₹ "+Cobit.money(total.amount),total.open>0?total.open+" "+Cobit.open(one):"",one.status,()->{ book=one.id; amounts=false; refresh(); });
            }
        } else {
            LinearLayout all=column(),usual=column(); List<Cobit.ItemList> own=store.own();
            if(own.isEmpty()) none(body,"No lists of your own yet. Make one, or open one of the trades below and tap New version.");
            for(Cobit.ItemList one:own) line(body,one.title(),"",count(one),"",()->{ list=one.id; refresh(); });
            all.addView(surface(body),new LayoutParams(-1,-2));
            LinearLayout head=row(); head.setPadding(dp(4),dp(12),0,dp(2)); head.addView(label("Items of work by trade",Type.BODY,Md.ON_SURFACE_VARIANT,500),new LayoutParams(0,-2,1)); head.addView(action("Trades",Md.PRIMARY,this::chooseTrades),new LayoutParams(-2,dp(40))); all.addView(head);
            for(Trades.Trade one:store.chosenTrades()) line(usual,one.list.title(),"",count(one.list),"",()->{ list=one.list.id; refresh(); });
            if(usual.getChildCount()>0) all.addView(surface(usual),new LayoutParams(-1,-2));
            addPage(all); return;
        }
        addPage(surface(body));
    }

    /** What is needed less often than the four lists. */
    private void showMore(CobitWeb web) {
        LinearLayout body=column(); int count=store.clients().size(); String name=store.profile().get("name");
        way(body,"Clients",count==0?"None yet":count==1?"1 client":count+" clients",()->go(Tab.CLIENTS));
        way(body,"Contractor",name.isEmpty()?"Your name, logo and address for the bills":name,()->go(Tab.PROFILE));
        way(body,"Settings","Metric or imperial, daily backup, Google Drive",()->go(Tab.SETTINGS));
        way(body,"Use on PC",web==null?"Work in the browser of a PC on the same Wi-Fi":web.paired()?"A PC is connected":"Waiting for the PC",()->go(Tab.PC));
        way(body,"About COBIT","Version "+CobitBrand.version(activity),this::about);
        addPage(surface(body));
    }
    private void way(LinearLayout body,String name,String about,Runnable click) {
        if(body.getChildCount()>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout line=row(),words=column(); line.setPadding(dp(Md.PAD),dp(10),dp(8),dp(10)); line.setMinimumHeight(dp(60)); words.addView(label(name,Type.TITLE,Md.ON_SURFACE,500));
        TextView more=label(about,Type.BODY,Md.ON_SURFACE_VARIANT,400); most(more,2); more.setPadding(0,dp(3),0,0); words.addView(more); line.addView(words,new LayoutParams(0,-2,1));
        ImageView next=new ImageView(activity); next.setImageDrawable(activity.getDrawable(getResources().getIdentifier("ic_next","drawable",activity.getPackageName()))); next.setColorFilter(Md.OUTLINE); line.addView(next,new LayoutParams(dp(24),dp(24)));
        pressed(line,click); body.addView(line,new LayoutParams(-1,-2));
    }
    /** Under the heading, scrolled when it is longer than the screen. */
    void addPage(View content) { LinearLayout all=column(); all.addView(content,new LayoutParams(-1,-2)); all.setPadding(0,0,0,dp(Md.MARGIN)); addView(scroll(all),new LayoutParams(-1,0,1)); }

    private static String about(Cobit.Book bill) { return (bill.work.isEmpty()?"":Cobit.label(bill)+"  ·  ")+BillPdf.day(bill.date)+(bill.client.isEmpty()?"":"  ·  "+bill.client)+(bill.from.isEmpty()?"":"  ·  from "+bill.from); }
    static String count(Cobit.ItemList list) { return list.items.size()+(list.items.size()==1?" item":" items"); }

    private void showProfile() {
        java.util.Map<String,String> profile=store.profile(); LinearLayout body=column();
        Bitmap logo=CobitLogo.picture(store.logo());
        LinearLayout first=row(); first.setPadding(dp(Md.PAD),0,dp(4),0);
        if(logo==null) { LinearLayout none=column(); none.setGravity(Gravity.CENTER_VERTICAL); none.addView(label("Company logo",Type.CAPTION,Md.ON_SURFACE_VARIANT,400)); TextView yet=label("None yet",Type.HEADER,Md.OUTLINE,500); yet.setPadding(0,dp(3),0,0); none.addView(yet); first.addView(none,new LayoutParams(0,-1,1)); }
        else {
            // On white, as it is on paper.
            ImageView shown=new ImageView(activity); shown.setImageBitmap(logo); shown.setAdjustViewBounds(true); shown.setMaxWidth(dp(130)); shown.setContentDescription("Company logo");
            android.graphics.drawable.GradientDrawable paper=new android.graphics.drawable.GradientDrawable(); paper.setColor(0xffffffff); paper.setCornerRadius(dp(Md.CORNER)); shown.setBackground(paper); shown.setPadding(dp(6),dp(4),dp(6),dp(4));
            first.addView(shown,new LayoutParams(-2,dp(42))); first.addView(new View(activity),new LayoutParams(0,1,1));
            first.addView(action("Remove",Md.ERROR,()->Popup.confirm(activity,"Remove the logo?","Bills are printed without it from then on.","Keep","Remove",()->store.setLogo(null))),new LayoutParams(-2,dp(40)));
        }
        first.addView(action(logo==null?"Choose a picture":"Replace",Md.PRIMARY,()->{
            try { activity.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PICTURE); }
            catch(android.content.ActivityNotFoundException none) { Md.toast(this,"No app here can choose a picture. Add it from the PC."); }
        }),new LayoutParams(-2,dp(40)));
        body.addView(first,new LayoutParams(-1,dp(54)));
        List<String> trades=new ArrayList<>(); for(Trades.Trade one:store.chosenTrades()) trades.add(one.list.name);
        field(body,"Trades",trades.isEmpty()?"None chosen":String.join(", ",trades),this::chooseTrades);
        for(String[] field:Cobit.PROFILE) {
            field(body,field[1],profile.get(field[0]),this::editProfile);
        }
        LinearLayout all=column(); all.addView(surface(body),new LayoutParams(-1,-2));
        TextView note=label("Printed at the top of every bill",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); note.setPadding(dp(4),dp(8),0,0); all.addView(note); addPage(all);
    }
    /** Which trades the contractor works in, and so which version 0 lists are shown. */
    private void chooseTrades() {
        LinearLayout body=column(),all=column();
        for(Trades.Trade one:store.trades.all.values()) {
            if(body.getChildCount()>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
            com.google.android.material.checkbox.MaterialCheckBox box=new com.google.android.material.checkbox.MaterialCheckBox(activity); box.setText(one.list.name); box.setTextSize(Type.HEADER); box.setTypeface(Md.font(500)); box.setTextColor(Md.ON_SURFACE);
            box.setButtonTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.PRIMARY,Md.ON_SURFACE_VARIANT})); box.setChecked(store.chosenTrades().contains(one)); box.setPadding(dp(8),0,0,0);
            box.setOnCheckedChangeListener((changed,on)->store.setTrade(one.id,on));
            LinearLayout line=row(); line.setPadding(dp(6),0,dp(Md.PAD),0); line.addView(box,new LayoutParams(0,-1,1)); body.addView(line,new LayoutParams(-1,dp(52)));
        }
        all.addView(surface(body),new LayoutParams(-1,-2));
        TextView note=label("Each trade adds a version 0 list of its usual items of work, for you to set rates in. Your own lists and bills stay when one is turned off.",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); most(note,4); note.setPadding(dp(4),dp(8),dp(4),0); all.addView(note);
        Popup.page(activity,"Trades",plainScroll(all),Popup.close("Close"));
    }
    /** One detail, its name over it. */
    void field(LinearLayout body,String name,String value,Runnable click) {
        if(body.getChildCount()>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout line=column(); line.setPadding(dp(Md.PAD),dp(8),dp(Md.PAD),dp(8)); line.addView(label(name,Type.CAPTION,Md.ON_SURFACE_VARIANT,400));
        TextView shown=label(value.isEmpty()?"Not filled in":value,Type.HEADER,value.isEmpty()?Md.OUTLINE:Md.ON_SURFACE,500); most(shown,4); shown.setPadding(0,dp(3),0,0); line.addView(shown);
        pressed(line,click); body.addView(line,new LayoutParams(-1,-2));
    }

    private void showSettings() {
        LinearLayout body=column(); int count=store.terms().size(); boolean daily=DailyBackup.on(activity),connected=DailyBackup.connected(activity);
        setting(body,"Measurements","For every bill and estimate not finalised",false,either("Metric","Imperial",store.imperial(),store::setImperial));
        setting(body,"Quotation terms",count==0?"None":count+(count==1?" term":" terms"),false,action("Edit",Md.PRIMARY,this::terms));
        setting(body,"Daily backup",DailyBackup.about(activity,false),DailyBackup.wrong(activity,false),either("Off","On",daily,on->DailyBackup.turn(activity,on)));
        setting(body,"Google Drive",DailyBackup.about(activity,true),DailyBackup.wrong(activity,true),connected?action("Disconnect",Md.ERROR,()->Popup.confirm(activity,"Disconnect Google Drive?","Daily backups stop going there. The file already in your Drive stays.","Keep","Disconnect",()->DailyBackup.disconnect(activity))):action("Connect",Md.PRIMARY,this::askDrive));
        LinearLayout both=row(); both.addView(action("Restore",Md.PRIMARY,this::chooseBackup),new LayoutParams(-2,dp(40))); both.addView(action("Back up now",Md.PRIMARY,this::backup),new LayoutParams(-2,dp(40)));
        setting(body,"Backup","Everything in one file",false,both);
        LinearLayout all=column(); all.addView(surface(body),new LayoutParams(-1,-2));
        TextView note=label("Daily backups are in Downloads/COBIT, one for each day with changes, the last 30 of them. The files are not encrypted.",Type.CAPTION,Md.ON_SURFACE_VARIANT,400); most(note,4); note.setPadding(dp(4),dp(8),dp(4),0); all.addView(note); addPage(all);
    }
    private void setting(LinearLayout body,String name,String about,boolean wrong,View control) {
        if(body.getChildCount()>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout line=row(),words=column(); line.setPadding(dp(Md.PAD),dp(9),dp(8),dp(9)); line.setMinimumHeight(dp(58));
        words.addView(label(name,Type.HEADER,Md.ON_SURFACE,500)); TextView more=label(about,Type.BODY,wrong?Md.ERROR:Md.ON_SURFACE_VARIANT,400); most(more,4); more.setPadding(0,dp(3),dp(8),0); words.addView(more);
        line.addView(words,new LayoutParams(0,-2,1)); line.addView(control,new LayoutParams(-2,-2)); body.addView(line,new LayoutParams(-1,-2));
    }

    // Google Drive

    private void askDrive() {
        if(!DailyBackup.hasDrive(activity)) {
            Popup.show(activity,"Install Google Drive first",Popup.text(activity,"Install the Google Drive app and sign in to it with your Google account. Then come back here and tap Connect.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close"),Popup.run("Get Google Drive",Popup.FILLED,()->{
                try { activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+DailyBackup.DRIVE_APP))); } catch(android.content.ActivityNotFoundException none) { Md.toast(this,"There is no Play Store on this phone"); }
            }));
            return;
        }
        Popup.show(activity,"Connect Google Drive",Popup.text(activity,"On the next screen, open the menu at the top left and choose Drive. Go to the folder you want and tap Save.\n\nCOBIT makes one file there and keeps it up to date. It cannot see anything else in your Drive.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Cancel"),Popup.run("Choose a place",Popup.FILLED,()->{
            try { activity.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,DailyBackup.FILE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),DRIVE); }
            catch(android.content.ActivityNotFoundException none) { Md.toast(this,"No app here can choose a place"); }
        }));
    }
    /** The file made for the backups. One made elsewhere, such as on the phone itself, is taken away again. */
    void connect(Uri file) {
        if(DailyBackup.DRIVE.equals(file.getAuthority())) { DailyBackup.connect(activity,file); return; }
        new Thread(()->{
            try { android.provider.DocumentsContract.deleteDocument(activity.getContentResolver(),file); }
            catch(java.io.FileNotFoundException | RuntimeException error) { android.util.Log.w("Cobit","Could not remove the empty file",error); }
        },"cobit-drive").start();
        Popup.show(activity,"That place is not in Google Drive",Popup.text(activity,"Tap Connect again, and choose Drive from the menu at the top left before you tap Save.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close"));
    }

    /** The picture chosen as the logo. Read away from the main thread, as it may come from a slow place. */
    void picked(Uri file) {
        new Thread(()->{
            String said;
            try { store.setLogo(CobitLogo.read(activity,file)); said="Logo added"; }
            catch(java.io.IOException | RuntimeException error) { android.util.Log.w("Cobit","Could not read the logo",error); said="That picture cannot be read"; }
            String text=said; post(()->Md.toast(this,text));
        },"cobit-logo").start();
    }

    private void editProfile() {
        java.util.Map<String,String> profile=store.profile(); String[] names=new String[Cobit.PROFILE.length],values=new String[names.length];
        for(int i=0;i<names.length;i++) { names[i]=Cobit.PROFILE[i][1]; values[i]=profile.get(Cobit.PROFILE[i][0]); }
        FormEditor.show(activity,"Contractor profile",names,values,typed->store.editProfile(now->{ for(int i=0;i<typed.length;i++) now.put(Cobit.PROFILE[i][0],typed[i]); }));
    }

    private void showPc(CobitWeb web) {
        LinearLayout body=column(); body.setPadding(dp(Md.PAD),dp(12),dp(Md.PAD),dp(14));
        if(web==null) body.addView(Popup.text(activity,"Work on your bills in the browser of a PC on the same Wi-Fi. They stay on this phone; the PC only shows them.",Type.HEADER,Md.ON_SURFACE));
        else {
            String address=CobitWeb.address(); LinearLayout both=column();
            String[][] steps={{"Open on the PC",address==null?"No Wi-Fi":address+":"+web.port()},{"Enter this code",web.code().substring(0,3)+" "+web.code().substring(3)}};
            for(String[] step:steps) {
                LinearLayout one=column(); one.addView(label(step[0],Type.CAPTION,Md.ON_SURFACE_VARIANT,400));
                one.addView(label(step[1],Type.DISPLAY,Md.ON_SURFACE,400),new LayoutParams(-1,dp(44)));
                if(both.getChildCount()>0) one.setPadding(0,dp(14),0,0);
                both.addView(one,new LayoutParams(-1,-2));
            }
            body.addView(both);
        }
        addView(surface(body),new LayoutParams(-1,-2));
        TextView note=label(web==null?"Use it on your own Wi-Fi: the page is not encrypted.":(web.paired()?"A PC is connected.":"Waiting for the PC.")+"  Not encrypted, so use your own Wi-Fi.  Stops after two hours without use.",
            Type.CAPTION,web!=null && web.paired()?Md.SUCCESS:Md.ON_SURFACE_VARIANT,400);
        most(note,3); note.setPadding(dp(4),dp(8),dp(4),0); addView(note);
    }

    private void about() {
        Popup.show(activity,"COBIT "+CobitBrand.version(activity),Popup.text(activity,"Contractor Billing Tool\n\nDeveloped by "+CobitBrand.DEVELOPER+"\n"+CobitBrand.SITE.substring(8),Type.TITLE,Md.ON_SURFACE),520,Popup.close("Close"),Popup.run("Open GitHub",Popup.TONAL,()->{
            try { activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(CobitBrand.SITE))); } catch(android.content.ActivityNotFoundException none) { Md.toast(this,"There is no browser on this phone"); }
        }));
    }

    // Backup

    private void years(List<String> years) {
        String[] names=new String[years.size()+1]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<names.length;i++) { String one=i<years.size()?years.get(i):""; names[i]=one.isEmpty()?"All years":"FY "+one; actions[i]=()->{ year=one; refresh(); }; }
        menu("Financial year",names,actions);
    }
    private void backup() {
        if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(this,"Backup needs Android 10"); return; }
        try {
            String name=CobitBackup.save(activity,store); DailyBackup.run(activity);
            Popup.show(activity,"Backup saved",Popup.text(activity,name+"\nIt is in Downloads/COBIT on this phone, with the contractor's details, clients, bills, estimates, contracts and item lists."+(DailyBackup.connected(activity)?"":" Keep a copy somewhere else too."),Type.TITLE,Md.ON_SURFACE),640,Popup.close("Done"));
        } catch(java.io.IOException | RuntimeException error) { android.util.Log.w("Cobit","Could not save a backup",error); Md.toast(this,"Could not save the backup"); }
    }
    private void chooseBackup() {
        if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(this,"Restoring needs Android 10"); return; }
        try { activity.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),BACKUP); }
        catch(android.content.ActivityNotFoundException none) { Md.toast(this,"No app here can choose a file. Restore it from the PC."); }
    }
    /** Asks before the chosen file takes the place of what is here. */
    void restore(Uri file) {
        new Thread(()->{
            CobitBackup read=null;
            try { java.io.InputStream in=activity.getContentResolver().openInputStream(file); if(in!=null) read=new CobitBackup(SharedFile.read(in)); }
            catch(java.io.IOException | RuntimeException error) { android.util.Log.w("Cobit","Could not read the backup",error); }
            CobitBackup backup=read;
            post(()->{
                if(backup==null) { Md.toast(this,"That is not a COBIT backup"); return; }
                Popup.confirm(activity,"Restore this backup?","It has "+backup.contents()+", from "+backup.made.replace('T',' ')+". It takes the place of what is here, of which a copy is saved in Downloads/COBIT first.","Cancel","Restore",()->{
                    try { backup.restore(activity,store); shut(); refresh(); Md.toast(this,"Backup restored"); }
                    catch(java.io.IOException | RuntimeException error) { android.util.Log.w("Cobit","Could not restore",error); Md.toast(this,"Could not restore. Nothing was changed."); }
                });
            });
        },"cobit-restore").start();
    }

    // Quotations

    /** The terms and conditions, each of them a tap away from being changed. */
    private void terms() {
        LinearLayout body=column(); Dialog[] page={null}; List<String> terms=store.terms();
        if(terms.isEmpty()) none(body,"No terms and conditions");
        for(int i=0;i<terms.size();i++) { int at=i; line(body,(i+1)+".  "+terms.get(i),"","","",()->{ page[0].dismiss(); term(at); }); }
        page[0]=Popup.page(activity,"Terms and conditions",plainScroll(surface(body)),Popup.close("Close"),Popup.run("Add",Popup.FILLED,()->term(store.terms().size())));
    }
    private void term(int at) {
        List<String> terms=store.terms();
        FormEditor.show(activity,"Term "+(at+1),new String[]{"Leave it empty to remove it"},new String[]{at<terms.size()?terms.get(at):""},true,null,null,typed->{
            List<String> now=store.terms();
            if(at<now.size()) now.set(at,typed[0]); else now.add(typed[0]);
            store.setTerms(now); terms();
        });
    }
    private void quote(Cobit.ItemList items) {
        int open=0; for(Cobit.Item item:items.items) if(item.rate==null) open++;
        if(items.items.isEmpty()) { Md.toast(this,"This list has no items yet"); return; }
        if(open==items.items.size()) { Md.toast(this,"No item has a rate yet. Set one before you quote."); return; }
        if(open>0) Md.toast(this,open+(open==1?" item has no rate and is":" items have no rate and are")+" left out of the quotation.");
        FormEditor.show(activity,"Quotation from "+items.title(),new String[]{"Name of work","Client","Quotation no."},new String[]{items.work,items.client,items.number},false,"Choose client",fields->clients.choose(client->fields[1].setText(client.get("name"))),typed->{
            store.editList(items.id,l->{ l.work=typed[0]; l.client=typed[1]; l.number=typed[2]; });
            Cobit.ItemList now=store.list(items.id); if(now!=null) send(BillPdf.fileName(now),BillPdf.of(now,store));
        });
    }

    // One bill

    /** Changes a bill, unless it was finalised meanwhile. */
    private void edit(String id,Consumer<Cobit.Book> change) {
        try { store.editBook(id,change); } catch(Cobit.Finalised locked) { Md.toast(this,locked.getMessage()); }
    }
    private void discount(Cobit.Book bill) {
        Cobit.Book copy=store.book(bill.id); if(copy!=null) DiscountEditor.show(activity,Cobit.total(copy).gross,copy.discount,typed->edit(bill.id,b->b.discount=Cobit.percent(typed)));
    }
    static int color(String status) { return status.equals("final")?Md.SUCCESS:status.equals("processing")?Md.PRIMARY:Md.ON_SURFACE_VARIANT; }
    private void status(Cobit.Book bill) { status(to->store.setStatus(bill.id,to)); }
    void status(Consumer<String> set) {
        String[] names=new String[Cobit.STATUSES.length]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<names.length;i++) { String[] status=Cobit.STATUSES[i]; names[i]=status[1]; actions[i]=()->set.accept(status[0]); }
        menu("Status",names,actions);
    }
    /** The status in the line at the top, which changes it when pressed. */
    void stamp(LinearLayout header,String of,Runnable click) {
        MaterialButton status=Md.button(activity,Md.CONTAINER_HIGHEST,color(of)); status.setText(Cobit.status(of)[1]); status.setTextSize(Type.BODY); status.setTypeface(Md.font(500));
        status.setPadding(dp(11),0,dp(11),0); status.setContentDescription("Status: "+Cobit.status(of)[1]); status.setOnClickListener(v->click.run());
        LayoutParams beside=new LayoutParams(-2,dp(32)); beside.setMargins(0,0,0,0); header.addView(status,beside);
    }
    /** Makes a bill from an estimate and opens it. */
    private void convert(Cobit.Book estimate) {
        Consumer<Boolean> make=measures->{
            Cobit.Book bill=store.convert(estimate.id,"running",measures); if(bill==null) return;
            go(Tab.BILLS); year=null; showBill(bill.id);
            Md.toast(this,Cobit.label(bill)+" made. "+Cobit.label(estimate)+" stays as it is.");
        };
        menu("Make a bill with",new String[]{"Items, rates and measurements","Items and rates only"},()->make.accept(true),()->make.accept(false));
    }

    private void showBook(Cobit.Book bill) {
        LinearLayout header=heading(bill.work.isEmpty()?Cobit.label(bill):bill.work,about(bill)+(bill.rates.isEmpty()?"":"  ·  "+bill.rates),this::details);
        boolean estimate=Cobit.estimate(bill),locked=Cobit.locked(bill); String word=estimate?"estimate":"bill";
        LinearLayout strip=strip(); strip.addView(either("Measurements","Abstract",amounts,on->{ amounts=on; refresh(); }),new LayoutParams(-2,-1)); strip.addView(new View(activity),new LayoutParams(0,1,1)); stamp(strip,bill.status,()->status(bill));
        header.addView(icon("ic_share","Share PDF",Md.PRIMARY,this::share),new LayoutParams(dp(40),dp(40)));
        java.util.LinkedHashMap<String,Runnable> more=new java.util.LinkedHashMap<>();
        if(!locked) {
            more.put("Edit details",this::details);
            if(!estimate) more.put("Type: "+Cobit.kind(bill.kind)[1],()->kind(bill));
            if(estimate) more.put("Make bill",()->convert(bill));
            if(estimate) more.put("Make a contract",()->contracts.make(bill.id));
            more.put(bill.rates.isEmpty()?"Choose rates":"Change rates",()->rates(null));
            more.put(bill.discount==null?"Give a discount":"Discount: "+Cobit.percent(bill)+"%",()->discount(bill));
        }
        more.put("Delete "+word,()->Popup.confirm(activity,"Delete this "+word+"?","Its measurements go with it. It cannot be brought back.","Keep","Delete",()->{ String id=bill.id; book=null; store.deleteBook(id); }));
        header.addView(icon("ic_more","More",Md.ON_SURFACE_VARIANT,()->menu(bill.work.isEmpty()?Cobit.label(bill):bill.work,more.keySet().toArray(new String[0]),more.values().toArray(new Runnable[0]))),new LayoutParams(dp(40),dp(40)));
        if(amounts) showAmounts(bill); else showMeasures(bill);
        Cobit.Total total=Cobit.total(bill);
        addView(rule(),new LayoutParams(-1,dp(1)));
        String note=total.open>0?total.open+(total.open==1?" item":" items")+" "+Cobit.open(bill)+": check the rate and measurements":"GST and other taxes are not included";
        foot(bill.discount!=null?"Net, excluding taxes":estimate?"Estimated, excluding taxes":"Total excluding taxes","₹ "+Cobit.money(total.amount),note,total.open>0,bill.discount==null?"":"₹ "+Cobit.money(total.gross)+" less "+Cobit.percent(bill)+"%",locked?null:()->discount(bill));
    }
    /** What it all comes to, under a page that scrolls. */
    void foot(String name,String sum,String note,boolean wrong,String off,Runnable discount) {
        LinearLayout foot=column(),first=row(),second=row(); foot.setPadding(dp(4),dp(8),dp(4),dp(10));
        first.addView(label(name,Type.BODY,Md.ON_SURFACE,500),new LayoutParams(0,-2,1)); first.addView(label(sum,Type.HEADLINE,Md.ON_SURFACE,500)); foot.addView(first);
        TextView left=label(note,Type.CAPTION,wrong?Md.ERROR:Md.ON_SURFACE_VARIANT,400); most(left,2); second.addView(left,new LayoutParams(0,-2,1));
        if(!off.isEmpty()) { TextView less=label(off,Type.CAPTION,Md.ON_SURFACE,500); less.setPadding(dp(8),0,0,0); if(discount!=null) less.setOnClickListener(v->discount.run()); second.addView(less); }
        second.setPadding(0,dp(4),0,0); foot.addView(second); addView(foot,new LayoutParams(-1,-2));
    }
    /** A second line under the heading, for what does not fit beside the name. */
    LinearLayout strip() { LinearLayout strip=row(); addView(strip,new LayoutParams(-1,dp(44))); return strip; }

    /** The one line at the top of an opened bill or list: back, its name with what belongs to it underneath, then what the caller adds. */
    LinearLayout heading(String title,String detail,Runnable edit) {
        LinearLayout header=row();
        header.addView(icon("ic_back","Back",Md.ON_SURFACE,this::back),new LayoutParams(dp(40),dp(40)));
        LinearLayout text=column(); text.setGravity(Gravity.CENTER_VERTICAL); text.setPadding(dp(4),0,dp(10),0); text.setOnClickListener(v->edit.run());
        TextView name=label(title,Type.TITLE,Md.ON_SURFACE,600),more=label(detail,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); most(name,2); most(more,2); more.setPadding(0,dp(3),0,0); header.setMinimumHeight(dp(Md.BAR)); header.setPadding(0,dp(6),0,dp(4));
        text.addView(name); text.addView(more); header.addView(text,new LayoutParams(0,-2,1));
        addView(header,new LayoutParams(-1,-2));
        return header;
    }

    /** The things that are seldom needed, behind one button. Those that delete are red. */
    void menu(String title,String[] names,Runnable... actions) {
        LinearLayout body=column(); Dialog[] open={null};
        for(int i=0;i<names.length;i++) {
            int at=i; if(i>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
            TextView choice=action(names[i],names[i].startsWith("Delete")?Md.ERROR:Md.ON_SURFACE,()->{ open[0].dismiss(); actions[at].run(); });
            choice.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); choice.setTextSize(Type.HEADER); choice.setPadding(dp(4),0,dp(4),0);
            body.addView(choice,new LayoutParams(-1,dp(46)));
        }
        // More than the screen holds is scrolled, the last one in sight cut so that it shows there are others.
        int most=getResources().getDisplayMetrics().heightPixels*2/3; LinearLayout shown=body;
        if(names.length*dp(47)>most) { shown=column(); shown.addView(plainScroll(body),new LayoutParams(-1,(most/dp(47)-1)*dp(47)+dp(28))); }
        open[0]=Popup.show(activity,title,shown,400,Popup.close("Close"));
    }

    /** Which bill it is decides its title. */
    private void kind(Cobit.Book bill) {
        String[] names=new String[Cobit.KINDS.length-1]; Runnable[] actions=new Runnable[names.length];
        for(int i=0;i<names.length;i++) { String[] kind=Cobit.KINDS[i]; // The last one is the estimate.
            names[i]=kind[1]; actions[i]=()->edit(bill.id,b->b.kind=kind[0]); }
        menu("Type of bill",names,actions);
    }

    private void showMeasures(Cobit.Book bill) {
        addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout body=column(); boolean locked=Cobit.locked(bill);
        for(int i=0;i<bill.entries.size();i++) {
            Cobit.Entry entry=bill.entries.get(i); Cobit.Unit unit=Cobit.unit(entry.item.unit); Cobit.Sum sum=Cobit.sum(entry);
            if(i>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
            LinearLayout band=row(); LinearLayout named=item(String.valueOf(i+1),entry.item.name,"",sum.wrong>0?"check":Cobit.figure(sum.quantity,unit)+" "+unit.name,"",sum.wrong>0?Md.ERROR:Md.ON_SURFACE,true);
            band.addView(named,new LayoutParams(0,-2,1));
            if(!locked) {
                band.addView(icon("ic_add","Add a measurement to "+entry.item.name,Md.PRIMARY,()->measure(entry.item.key,null)),new LayoutParams(dp(38),dp(40)));
                band.addView(icon("ic_trash","Remove "+entry.item.name,Md.OUTLINE,()->remove(entry)),new LayoutParams(dp(38),dp(40)));
            }
            body.addView(band,new LayoutParams(-1,-2));
            for(int r=0;r<entry.rows.size();r++) {
                Cobit.Row row=entry.rows.get(r); String quantity; boolean wrong=false;
                try { BigDecimal value=Cobit.quantity(row.cells,unit); quantity=value==null?"":Cobit.figure(value,unit); }
                catch(IllegalArgumentException | ArithmeticException error) { quantity="check"; wrong=true; }
                LinearLayout line=item("",row.cells[0].isEmpty()?"Measurement "+(r+1):row.cells[0],sizes(row.cells,bill.imperial),quantity,"",wrong?Md.ERROR:Md.ON_SURFACE,false);
                if(!locked) pressed(line,()->measure(entry.item.key,row.id));
                body.addView(line,new LayoutParams(-1,-2));
            }
        }
        if(!locked) {
            if(!bill.entries.isEmpty()) body.addView(rule(),new LayoutParams(-1,dp(1)));
            LinearLayout next=row(); next.addView(action("Add item of work",Md.PRIMARY,this::addItem),new LayoutParams(-2,dp(44))); next.addView(new View(activity),new LayoutParams(0,1,1));
            if(Cobit.estimate(bill)) next.addView(action("Make bill",Md.PRIMARY,()->convert(bill)),new LayoutParams(-2,dp(44)));
            body.addView(next,new LayoutParams(-1,-2));
        } else if(Cobit.estimate(bill)) body.addView(action("Make bill",Md.PRIMARY,()->convert(bill)),new LayoutParams(-2,dp(44)));
        addView(scroll(body),new LayoutParams(-1,0,1));
    }
    /** Nos and dimensions as they are multiplied, those left out aside. */
    private static String sizes(String[] cells,boolean imperial) {
        StringBuilder text=new StringBuilder(cells[1]);
        for(int i=2;i<5;i++) if(!cells[i].isEmpty()) text.append(text.length()==0?"":" × ").append(Cobit.length(cells[i],imperial));
        return text.toString();
    }

    private void showAmounts(Cobit.Book bill) {
        addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout body=column();
        for(int i=0;i<bill.entries.size();i++) {
            Cobit.Entry entry=bill.entries.get(i); Cobit.Unit unit=Cobit.unit(entry.item.unit); Cobit.Sum sum=Cobit.sum(entry);
            if(i>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
            LinearLayout line=item(String.valueOf(i+1),entry.item.name,(sum.wrong>0?"Check the measurements":Cobit.figure(sum.quantity,unit)+" "+unit.name)+(entry.item.rate==null?"  ·  no rate set":"  at  ₹ "+Cobit.money(entry.item.rate)),
                sum.amount==null?Cobit.open(bill):"₹ "+Cobit.money(sum.amount),"",sum.amount==null?Md.ERROR:Md.ON_SURFACE,true);
            pressed(line,()->{ amounts=false; refresh(); }); body.addView(line,new LayoutParams(-1,-2));
        }
        if(bill.entries.isEmpty()) none(body,"No items of work yet");
        addView(scroll(body),new LayoutParams(-1,0,1));
    }

    /** One numbered row: words over a quieter line at the left, a figure over another at the right. */
    LinearLayout item(String number,String title,String detail,String right,String under,int color,boolean strong) {
        LinearLayout line=row(); line.setGravity(Gravity.TOP); line.setPadding(dp(4),dp(strong?11:7),dp(4),dp(strong?11:7));
        line.addView(label(number,Type.BODY,Md.ON_SURFACE_VARIANT,400),new LayoutParams(dp(26),-2));
        LinearLayout words=column(),figures=column();
        TextView head=label(title,strong?Type.HEADER:Type.BODY,strong?Md.ON_SURFACE:Md.ON_SURFACE_VARIANT,strong?500:400); most(head,3); words.addView(head);
        if(!detail.isEmpty()) { TextView more=label(detail,strong?Type.BODY:Type.CAPTION,strong?Md.ON_SURFACE_VARIANT:Md.OUTLINE,400); most(more,2); more.setPadding(0,dp(4),0,0); words.addView(more); }
        line.addView(words,new LayoutParams(0,-2,1)); figures.setPadding(dp(10),0,0,0);
        TextView figure=label(right,strong?Type.HEADER:Type.BODY,color,strong?500:400); figure.setGravity(Gravity.RIGHT); figures.addView(figure,new LayoutParams(-1,-2));
        if(!under.isEmpty()) { TextView more=label(under,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); more.setGravity(Gravity.RIGHT); more.setPadding(0,dp(5),0,0); figures.addView(more,new LayoutParams(-1,-2)); }
        line.addView(figures,new LayoutParams(-2,-2));
        return line;
    }

    private void remove(Cobit.Entry entry) {
        String id=book; Runnable go=()->edit(id,b->b.entries.removeIf(one->one.item.key.equals(entry.item.key)));
        if(entry.rows.isEmpty()) go.run();
        else Popup.confirm(activity,"Remove this item?","Its measurements go with it.","Keep","Remove",go);
    }

    private void details() {
        String id=book; Cobit.Book bill=store.book(id); if(bill==null) return;
        if(Cobit.locked(bill)) { Md.toast(this,new Cobit.Finalised().getMessage()); return; }
        String word=Cobit.estimate(bill)?"Estimate":"Bill";
        FormEditor.show(activity,word+" details",new String[]{"Name of work","Client",word+" no."},new String[]{bill.work,bill.client,bill.number},false,"Choose client",fields->clients.choose(client->fields[1].setText(client.get("name"))),typed->{
            edit(id,b->{ b.work=typed[0]; b.client=typed[1]; b.number=typed[2]; });
            java.time.LocalDate day; try { day=java.time.LocalDate.parse(bill.date); } catch(RuntimeException none) { day=java.time.LocalDate.now(); }
            DateTimePopup.date(activity,day,picked->edit(id,b->b.date=picked.toString()));
        });
    }

    /** One measurement. */
    private void measure(String key,String rowId) {
        String id=book; Cobit.Book bill=store.book(id); if(bill==null) return;
        Cobit.Entry entry=bill.entry(key); if(entry==null) return;
        Cobit.Row row=rowId==null?null:entry.row(rowId);
        String[] cells=row==null?new String[]{"","","","",""}:row.cells;
        int number=row==null?entry.rows.size()+1:entry.rows.indexOf(row)+1;
        MeasureEditor.show(activity,number,bill.imperial,row==null,cells,new MeasureEditor.Result() {
            @Override public void save(String[] saved,boolean another) {
                if(!String.join("",saved).isEmpty()) edit(id,b->{
                    Cobit.Entry now=b.entry(key); if(now==null) return;
                    Cobit.Row old=rowId==null?null:now.row(rowId);
                    if(old!=null) old.cells=saved; else now.rows.add(new Cobit.Row(CobitStore.id(),saved));
                });
                if(another) measure(key,null);
            }
            @Override public void delete() { edit(id,b->{ Cobit.Entry now=b.entry(key); if(now!=null) now.rows.removeIf(one->one.id.equals(rowId)); }); }
        });
    }

    private void addItem() {
        String id=book; Cobit.Book bill=store.book(id); if(bill==null) return;
        Cobit.ItemList from=store.list(bill.list);
        if(from==null) { rates(this::addItem); return; }
        LinearLayout body=column(); Dialog[] page={null};
        for(Cobit.Item item:from.items) {
            if(bill.entry(item.key)!=null) continue;
            line(body,item.name,"",item.rate==null?"no rate":"₹ "+Cobit.money(item.rate)+" per "+item.unit,"",()->{
                edit(id,b->add(b,from,item)); page[0].dismiss(); measure(item.key,null);
            });
        }
        if(body.getChildCount()==0) none(body,from.items.isEmpty()?from.title()+" has no items yet":"Every item of "+from.title()+" is in here already");
        page[0]=Popup.page(activity,"Add from "+from.title(),plainScroll(surface(body)),Popup.close("Close"));
    }

    /** Lets a list and version be chosen for the rates; `then` runs once they are applied. */
    private void rates(Runnable then) {
        String id=book; List<Cobit.ItemList> lists=store.lists(); Cobit.Book bill=store.book(id); if(bill==null) return;
        LinearLayout body=column(); Dialog[] page={null};
        if(lists.isEmpty()) none(body,"No item lists yet. Make one under Lists first.");
        for(Cobit.ItemList one:lists) line(body,one.title(),"",one.id.equals(bill.list)?"In use":count(one),"",()->{
            int[] missing={0}; edit(id,b->missing[0]=Cobit.apply(b,one)); page[0].dismiss();
            Md.toast(this,missing[0]==0?"Rates of "+one.title()+" applied":missing[0]+(missing[0]==1?" item has":" items have")+" no rate in "+one.title()+" and kept the old one");
            if(then!=null) then.run();
        });
        page[0]=Popup.page(activity,"Apply rates from",plainScroll(surface(body)),Popup.close("Close"));
    }

    private void share() {
        Cobit.Book bill=store.book(book); if(bill==null) return;
        if(bill.entries.isEmpty()) { Md.toast(this,"There are no items of work yet"); return; }
        send(BillPdf.fileName(bill),BillPdf.of(bill,store));
    }
    void send(String name,Consumer<BillPdf> what) {
        if(android.os.Build.VERSION.SDK_INT<29) { Md.toast(this,"PDF export needs Android 10"); return; }
        Uri file;
        try { file=BillPdf.export(activity,name,what); }
        catch(java.io.IOException | RuntimeException error) { android.util.Log.w("Cobit","Could not make the PDF",error); Md.toast(this,"Could not make the PDF"); return; }
        Intent send=new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newUri(activity.getContentResolver(),name,file));
        String whatsapp=null;
        for(String app:new String[]{"com.whatsapp","com.whatsapp.w4b"}) if(whatsapp==null && activity.getPackageManager().getLaunchIntentForPackage(app)!=null) whatsapp=app;
        String to=whatsapp;
        Popup.Action others=Popup.run("Other apps",Popup.TONAL,()->activity.startActivity(Intent.createChooser(send,"Send "+name)));
        String text=name+"\nIt is in Downloads/COBIT on this phone.";
        if(to==null) Popup.show(activity,"PDF saved",Popup.text(activity,text+"\n\nWhatsApp is not on this phone. To send it from your PC, open More, Use on PC.",Type.TITLE,Md.ON_SURFACE),640,Popup.close("Done"),others);
        else Popup.show(activity,"PDF saved",Popup.text(activity,text,Type.TITLE,Md.ON_SURFACE),640,Popup.close("Done"),others,Popup.run("WhatsApp",Popup.FILLED,()->activity.startActivity(new Intent(send).setPackage(to))));
    }

    // One item list

    /** Version 0 of a trade, which is only looked at, copied and billed from. */
    private void showTrade(Cobit.ItemList items) {
        heading(items.title(),count(items),()->{});
        LinearLayout strip=strip(); strip.addView(action("New version",Md.PRIMARY,()->renew(items)),new LayoutParams(-2,dp(40)));
        TextView note=label(Trades.NOTE,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); most(note,5); note.setPadding(dp(4),0,dp(4),dp(10)); addView(note);
        addView(rule(),new LayoutParams(-1,dp(1))); LinearLayout body=column();
        for(int i=0;i<items.items.size();i++) {
            Cobit.Item item=items.items.get(i); if(i>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
            LinearLayout line=item(String.valueOf(i+1),item.name,"",item.unit,"",Md.ON_SURFACE_VARIANT,false);
            pressed(line,()->Md.toast(this,"Tap New version to set your own rate")); body.addView(line,new LayoutParams(-1,-2));
        }
        addView(scroll(body),new LayoutParams(-1,0,1));
    }
    private void renew(Cobit.ItemList items) {
        Cobit.ItemList next=store.duplicate(items.id); if(next==null) return;
        list=next.id; refresh(); Md.toast(this,next.title()+" made. "+items.title()+" stays as it is.");
    }

    private void showList(Cobit.ItemList items) {
        if(Trades.is(items.id)) { showTrade(items); return; }
        LinearLayout header=heading(items.title(),count(items)+"  ·  Rates exclude taxes",this::rename);
        LinearLayout strip=strip(); strip.addView(action("Quotation",Md.PRIMARY,()->quote(items)),new LayoutParams(-2,dp(40)));
        strip.addView(action("New version",Md.PRIMARY,()->renew(items)),new LayoutParams(-2,dp(40)));
        header.addView(icon("ic_more","More",Md.ON_SURFACE_VARIANT,()->menu(items.title(),new String[]{"Rename","Quotation terms","Delete list"},this::rename,this::terms,
            ()->Popup.confirm(activity,"Delete "+items.title()+"?","Bills made with it keep their rates. Other versions stay.","Keep","Delete",()->{ String id=items.id; list=null; store.deleteList(id); }))),new LayoutParams(dp(40),dp(40)));
        addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout body=column();
        for(int i=0;i<items.items.size();i++) {
            Cobit.Item item=items.items.get(i); int number=i+1;
            LinearLayout line=item(String.valueOf(number),item.name,"",item.rate==null?"not set":"₹ "+Cobit.money(item.rate),"per "+item.unit,item.rate==null?Md.ERROR:Md.ON_SURFACE,true);
            pressed(line,()->item(number,false,item));
            body.addView(line,new LayoutParams(-1,-2)); body.addView(rule(),new LayoutParams(-1,dp(1)));
        }
        TextView add=action("Add item",Md.PRIMARY,()->item(items.items.size()+1,true,new Cobit.Item(CobitStore.id()))); 
        body.addView(add,new LayoutParams(-2,dp(44)));
        addView(scroll(body),new LayoutParams(-1,0,1));
    }

    private void item(int number,boolean adding,Cobit.Item item) {
        String id=list;
        ItemEditor.show(activity,number,adding,item,new ItemEditor.Result() {
            @Override public void save(Cobit.Item saved,boolean another) {
                store.editList(id,l->put(l,saved));
                Cobit.ItemList now=store.list(id);
                if(another && now!=null) item(now.items.size()+1,true,new Cobit.Item(CobitStore.id()));
            }
            @Override public void delete() { store.editList(id,l->l.items.removeIf(one->one.key.equals(item.key))); }
        });
    }

    private void rename() {
        String id=list; Cobit.ItemList items=store.list(id); if(items==null) return;
        FormEditor.show(activity,"Name of the list",new String[]{"Name"},new String[]{items.name},typed->store.editList(id,l->l.name=typed[0]));
    }

    // Parts

    /** One line of a list; put the list on a `surface`. */
    void line(LinearLayout body,String title,String detail,String right,String warning,Runnable click) { line(body,title,detail,right,warning,(String)null,click); }
    void line(LinearLayout body,String title,String detail,String right,String warning,String status,Runnable click) {
        if(body.getChildCount()>0) body.addView(rule(),new LayoutParams(-1,dp(1)));
        LinearLayout entry=column(),first=row(); entry.setGravity(Gravity.CENTER_VERTICAL); entry.setPadding(dp(Md.PAD),dp(10),dp(Md.PAD),dp(10)); entry.setMinimumHeight(dp(48));
        TextView head=label(title,Type.HEADER,Md.ON_SURFACE,500); most(head,detail.isEmpty()?6:2); first.addView(head,new LayoutParams(0,-2,1));
        if(!right.isEmpty()) { TextView end=label(right,Type.HEADER,detail.isEmpty()?Md.ON_SURFACE_VARIANT:Md.ON_SURFACE,detail.isEmpty()?400:500); end.setPadding(dp(12),0,0,0); first.addView(end); }
        entry.addView(first,new LayoutParams(-1,-2));
        if(!detail.isEmpty() || status!=null) {
            LinearLayout second=row(); second.setPadding(0,dp(5),0,0);
            TextView more=label(detail,Type.CAPTION,Md.ON_SURFACE_VARIANT,400); most(more,2); second.addView(more,new LayoutParams(0,-2,1));
            if(status!=null) {
                TextView state=label(Cobit.status(status)[1],Type.CAPTION,color(status),500); state.setPadding(dp(8),dp(4),dp(8),dp(4)); state.setBackground(Md.shape(activity,Md.CONTAINER_HIGHEST));
                LayoutParams beside=new LayoutParams(-2,-2); beside.setMargins(dp(8),0,0,0); second.addView(state,beside);
            }
            entry.addView(second,new LayoutParams(-1,-2));
        }
        if(!warning.isEmpty()) { TextView note=label(warning,Type.CAPTION,Md.ERROR,500); note.setPadding(0,dp(5),0,0); entry.addView(note); }
        pressed(entry,click);
        body.addView(entry,new LayoutParams(-1,-2));
    }
    /** Runs on a tap and shows Material's ripple. */
    void pressed(View view,Runnable click) {
        android.util.TypedValue ripple=new android.util.TypedValue(); activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);
        view.setBackgroundResource(ripple.resourceId); view.setOnClickListener(v->click.run());
    }
    MaterialButton icon(String name,String says,int color,Runnable click) {
        MaterialButton button=Md.button(activity,0,color);
        button.setIcon(activity.getDrawable(getResources().getIdentifier(name,"drawable",activity.getPackageName()))); button.setIconTint(android.content.res.ColorStateList.valueOf(color));
        button.setIconSize(dp(20)); button.setIconPadding(0); button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setContentDescription(says); button.setOnClickListener(v->click.run());
        return button;
    }
    void none(LinearLayout body,String text) { TextView none=label(text,Type.BODY,Md.OUTLINE,400); most(none,6); none.setPadding(dp(Md.PAD),dp(14),dp(Md.PAD),dp(14)); body.addView(none); }

    /** The bar at the foot of the screen. */
    View navigation() {
        bar=new BottomNavigationView(activity); bar.setBackgroundColor(Md.CONTAINER); bar.setElevation(0); bar.setLabelVisibilityMode(BottomNavigationView.LABEL_VISIBILITY_LABELED); bar.setMinimumHeight(0);
        String[][] all={{"Bills","ic_receipt"},{"Estimates","ic_estimate"},{"Contracts","ic_contract"},{"Lists","ic_list"},{"More","ic_menu"}};
        for(int i=0;i<all.length;i++) bar.getMenu().add(0,i+1,i,all[i][0]).setIcon(getResources().getIdentifier(all[i][1],"drawable",activity.getPackageName()));
        android.content.res.ColorStateList colors=new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{Md.ON_SURFACE,Md.ON_SURFACE_VARIANT});
        bar.setItemIconTintList(colors); bar.setItemTextColor(colors); bar.setItemIconSize(dp(22)); bar.setItemActiveIndicatorColor(android.content.res.ColorStateList.valueOf(Md.PRIMARY_CONTAINER));
        bar.setItemActiveIndicatorShapeAppearance(com.google.android.material.shape.ShapeAppearanceModel.builder().setAllCornerSizes(dp(Md.CORNER)).build()); bar.setItemActiveIndicatorHeight(dp(28)); bar.setItemActiveIndicatorWidth(dp(52));
        bar.setItemPaddingTop(dp(8)); bar.setItemPaddingBottom(dp(8)); face(bar);
        bar.setOnItemSelectedListener(chosen->{ Tab to=Tab.values()[chosen.getItemId()-1]; if(to!=tab || book!=null || list!=null || contracts.open!=null || clients.open!=null) { tab=to; shut(); refresh(); } return true; });
        return bar;
    }
    /** The library would use the phone's own font. */
    private static void face(View view) {
        if(view instanceof TextView) ((TextView)view).setTypeface(Md.font(500));
        if(view instanceof android.view.ViewGroup) for(int i=0;i<((android.view.ViewGroup)view).getChildCount();i++) face(((android.view.ViewGroup)view).getChildAt(i));
    }

    /** Two choices side by side, of which one is always on. */
    private View either(String first,String second,boolean on,Consumer<Boolean> choose) { return choice(new String[]{first,second},on?1:0,at->choose.accept(at==1)); }
    View choice(String[] names,int chosen,Consumer<Integer> choose) {
        MaterialButtonToggleGroup group=new MaterialButtonToggleGroup(activity); group.setSingleSelection(true); group.setSelectionRequired(true); group.setGravity(Gravity.CENTER_VERTICAL);
        int[] ids=new int[names.length];
        for(int i=0;i<names.length;i++) {
            ids[i]=View.generateViewId();
            MaterialButton button=new MaterialButton(activity,null,com.google.android.material.R.attr.materialButtonOutlinedStyle);
            button.setId(ids[i]); button.setText(names[i]); button.setTextSize(Type.BODY); button.setTypeface(Md.font(500)); button.setLetterSpacing(0);
            button.setMinWidth(0); button.setMinimumWidth(0); button.setMinHeight(0); button.setMinimumHeight(0); button.setInsetTop(0); button.setInsetBottom(0);
            button.setPadding(dp(11),0,dp(11),0); button.setCornerRadius(dp(Md.CORNER));
            group.addView(button,new LayoutParams(-2,dp(32)));
        }
        group.check(ids[chosen]);
        group.addOnButtonCheckedListener((which,id,checked)->{ if(checked) for(int i=0;i<ids.length;i++) if(ids[i]==id) { int at=i; post(()->choose.accept(at)); } });
        return group;
    }

    MaterialCardView surface(View content) {
        MaterialCardView card=new MaterialCardView(activity); card.setCardBackgroundColor(Md.CONTAINER); card.setRadius(dp(Md.CORNER)); card.setCardElevation(0); card.setStrokeWidth(0);
        card.addView(content,new MaterialCardView.LayoutParams(-1,-1));
        return card;
    }

    TextView solid(String name,Runnable click) {
        TextView button=Md.button(activity,Md.action,Md.onAction); button.setText(name); button.setTextSize(Type.HEADER); button.setTypeface(Md.font(600));
        button.setPadding(dp(18),0,dp(18),0); button.setOnClickListener(v->click.run());
        return button;
    }
    TextView action(String value,int color,Runnable click) {
        TextView text=Md.button(activity,0,color); text.setText(value); text.setTextSize(Type.BODY); text.setTypeface(Md.font(500));
        text.setPadding(dp(11),0,dp(11),0); text.setOnClickListener(v->click.run());
        return text;
    }

    TextView label(String value,float size,int color,int weight) {
        TextView text=new TextView(activity); text.setText(value); text.setTextSize(size); text.setTextColor(color); text.setTypeface(Md.font(weight));
        text.setGravity(Gravity.CENTER_VERTICAL); text.setIncludeFontPadding(false);
        return text;
    }
    /** Wrapped onto so many lines, and cut after that. */
    static void most(TextView text,int lines) { text.setMaxLines(lines); text.setEllipsize(TextUtils.TruncateAt.END); }
    View rule() { MaterialDivider line=new MaterialDivider(activity); line.setDividerColor(Md.CONTAINER_HIGHEST); return line; }
    LinearLayout column() { LinearLayout view=new LinearLayout(activity); view.setOrientation(VERTICAL); return view; }
    LinearLayout row() { LinearLayout view=new LinearLayout(activity); view.setGravity(Gravity.CENTER_VERTICAL); return view; }
    ScrollView plainScroll(View content) { ScrollView view=new ScrollView(activity); view.setVerticalScrollBarEnabled(false); view.addView(content); return view; }
    ScrollView scroll(View content) { return scroll=plainScroll(content); }
    int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
}

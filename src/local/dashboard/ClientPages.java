package local.dashboard;

import android.app.Dialog;
import android.widget.LinearLayout;
import android.widget.LinearLayout.LayoutParams;
import android.widget.TextView;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The list of clients on the phone, and one of them with everything made for them. */
final class ClientPages {
    private final CobitView view;
    private final CobitStore store;
    /** The client on show. */
    String open;

    ClientPages(CobitView view) { this.view=view; store=view.store; }

    void list(LinearLayout body) {
        List<Client> clients=store.clients();
        if(clients.isEmpty()) view.none(body,"No clients yet. Add one and choose them for a bill, an estimate, a contract or a quotation.");
        for(Client client:clients) view.line(body,client.name(),reach(client),"","",()->{ open=client.id; view.refresh(); });
    }
    private static String reach(Client client) {
        StringBuilder text=new StringBuilder();
        for(String field:new String[]{"person","phone","email","address"}) if(!client.get(field).isEmpty()) text.append(text.length()==0?"":"  ·  ").append(client.get(field));
        return text.length()==0?"No details yet":text.toString();
    }

    /** False if none is open. */
    boolean show() {
        Client client=open==null?null:store.client(open);
        if(client==null) { open=null; return false; }
        LinearLayout header=view.heading(client.name(),reach(client),()->edit(client.id,null));
        header.addView(view.action("Edit",Md.PRIMARY,()->edit(client.id,null)),new LayoutParams(-2,view.dp(40)));
        header.addView(view.icon("ic_more","More",Md.ON_SURFACE_VARIANT,()->view.menu(client.name(),new String[]{"Edit details","Delete client"},()->edit(client.id,null),
            ()->Popup.confirm(view.activity,"Delete this client?","Their bills, estimates and contracts stay, with the name on them.","Keep","Delete",()->{ open=null; store.deleteClient(client.id); }))),new LayoutParams(view.dp(40),view.dp(40)));
        LinearLayout body=view.column();
        for(Cobit.Book book:store.books()) if(book.clientId.equals(client.id)) {
            Cobit.Total total=Cobit.total(book);
            view.line(body,book.work.isEmpty()?Cobit.label(book):book.work,Cobit.label(book)+"  ·  "+BillPdf.day(book.date),"₹ "+Cobit.money(total.amount),"",book.status,()->view.showBill(book.id));
        }
        for(Contract contract:store.contracts()) if(contract.clientId.equals(client.id))
            view.line(body,contract.title(),contract.label()+"  ·  "+Contract.type(contract.type)[1]+"  ·  "+BillPdf.day(contract.date),contract.value(),"",contract.status,()->view.showContract(contract.id));
        if(body.getChildCount()==0) view.none(body,"Nothing made for this client yet");
        view.addView(new android.view.View(view.activity),new LayoutParams(1,view.dp(6)));
        view.addView(view.scroll(view.surface(body)),new LayoutParams(-1,-2));
        return true;
    }

    /** Asks for the details of this client, or of a new one if the id is empty. `then` gets the client once stored. */
    void edit(String id,Consumer<Client> then) {
        Client client=id.isEmpty()?new Client("",0):store.client(id); if(client==null) return;
        String[] names=new String[Client.FIELDS.length],values=new String[names.length];
        for(int i=0;i<names.length;i++) { names[i]=Client.FIELDS[i][1]; values[i]=client.get(Client.FIELDS[i][0]); }
        FormEditor.show(view.activity,id.isEmpty()?"New client":"Client details",names,values,typed->{
            if(typed[0].isEmpty()) { Md.toast(view,"A client needs a name"); return; }
            Map<String,String> fields=new java.util.HashMap<>(); for(int i=0;i<typed.length;i++) fields.put(Client.FIELDS[i][0],typed[i]);
            String same=store.clientId(typed[0]);
            if(!same.isEmpty() && !same.equals(id)) { Md.toast(view,typed[0]+" is in the list already"); return; }
            String saved=store.saveClient(id,fields);
            if(then!=null && saved!=null) then.accept(store.client(saved));
        });
    }

    /** Lets a client be picked from the list or added to it. */
    void choose(Consumer<Client> then) {
        LinearLayout body=view.column(); Dialog[] page={null}; List<Client> clients=store.clients();
        if(clients.isEmpty()) view.none(body,"No clients yet");
        for(Client client:clients) view.line(body,client.name(),reach(client),"","",()->{ page[0].dismiss(); then.accept(client); });
        page[0]=Popup.page(view.activity,"Choose client",view.plainScroll(view.surface(body)),Popup.close("Close"),Popup.run("New client",Popup.FILLED,()->edit("",then)));
    }
}

package local.dashboard;

/** Someone the contractor works for. */
final class Client {
    /** In the order they are asked for: the stored name and the one shown. */
    static final String[][] FIELDS={{"name","Client's name"},{"person","Contact person"},{"registration","GSTIN or PAN"},{"phone","Phone"},{"email","Email"},{"address","Address"}};

    final String id; final long created;
    final java.util.Map<String,String> fields=new java.util.LinkedHashMap<>();
    Client(String id,long created) { this.id=id; this.created=created; for(String[] field:FIELDS) fields.put(field[0],""); }
    String get(String field) { return fields.getOrDefault(field,""); }
    String name() { return get("name").isEmpty()?"Client without a name":get("name"); }
    static boolean same(String one,String other) { return !one.trim().isEmpty() && one.trim().equalsIgnoreCase(other.trim()); }

    /** As they stand on this bill or estimate; one that is finalised keeps what it was finalised with. */
    static String block(Cobit.Book book,Client client) { return Cobit.locked(book) && !book.billed.isEmpty()?book.billed:block(book.client,client); }
    /** Name, address and registration, as they stand on a bill. */
    static String block(String name,Client client) {
        if(client==null) return name;
        return name+(client.get("address").isEmpty()?"":"\n"+client.get("address"))+(client.get("registration").isEmpty()?"":"\nGSTIN / PAN "+client.get("registration"));
    }
}

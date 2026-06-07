package net.faris.probability;

public class TransactionEntry {
    private final short id;
    private final long sentNanos;
    private boolean confirmed;

    public TransactionEntry(short id, long sentNanos) {
        this.id = id;
        this.sentNanos = sentNanos;
    }

    public short getId() { return id; }
    public long getSentNanos() { return sentNanos; }
    public boolean isConfirmed() { return confirmed; }
    public void setConfirmed(boolean confirmed) { this.confirmed = confirmed; }
}

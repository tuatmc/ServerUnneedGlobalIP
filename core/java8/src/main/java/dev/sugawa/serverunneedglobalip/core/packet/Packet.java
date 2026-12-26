package dev.sugawa.serverunneedglobalip.core.packet;

import java.nio.ByteBuffer;

/** Sug packet. Only the nested classes can extend it. */
public abstract class Packet {
    private Packet() {}

    /** Calls the method of the visitor for the type of this packet. */
    public abstract <R> R accept(Visitor<R> visitor);

    /**
     * Handling of each packet type.
     *
     * @param <R> type of the result
     */
    public interface Visitor<R> {
        /** Handles HELLO. */
        R visitHello(Hello hello);

        /** Handles DATA. */
        R visitData(Data data);

        /** Handles ACK. */
        R visitAck(Ack ack);

        /** Handles FIN. */
        R visitFin(Fin fin);
    }

    /** Packet that establishes a connection. */
    public static final class Hello extends Packet {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visitHello(this);
        }
    }

    /** Packet that carries data. */
    public static final class Data extends Packet {
        /** Byte position of the start of the payload. */
        private final int seqnum;

        /** Next byte position after the received data. */
        private final int acknum;

        /** Whether the receiving side has a gap. */
        private final boolean gap;

        /** Data of at least 1 byte. */
        private final ByteBuffer payload;

        public Data(int seqnum, int acknum, boolean gap, ByteBuffer payload) {
            this.seqnum = seqnum;
            this.acknum = acknum;
            this.gap = gap;
            this.payload = payload;
        }

        /** Returns the byte position of the start of the payload. */
        public int seqnum() {
            return seqnum;
        }

        /** Returns the next byte position after the received data. */
        public int acknum() {
            return acknum;
        }

        /** Returns whether the receiving side has a gap. */
        public boolean gap() {
            return gap;
        }

        /** Returns the data. */
        public ByteBuffer payload() {
            return payload;
        }

        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visitData(this);
        }
    }

    /** Notification of the received position. */
    public static final class Ack extends Packet {
        /** Next byte position after the received data. */
        private final int acknum;

        /** Whether the receiving side has a gap. */
        private final boolean gap;

        public Ack(int acknum, boolean gap) {
            this.acknum = acknum;
            this.gap = gap;
        }

        /** Returns the next byte position after the received data. */
        public int acknum() {
            return acknum;
        }

        /** Returns whether the receiving side has a gap. */
        public boolean gap() {
            return gap;
        }

        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visitAck(this);
        }
    }

    /** Notification of the end of sending. */
    public static final class Fin extends Packet {
        /** Next byte position after the last DATA. */
        private final int seqnum;

        public Fin(int seqnum) {
            this.seqnum = seqnum;
        }

        /** Returns the next byte position after the last DATA. */
        public int seqnum() {
            return seqnum;
        }

        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visitFin(this);
        }
    }
}

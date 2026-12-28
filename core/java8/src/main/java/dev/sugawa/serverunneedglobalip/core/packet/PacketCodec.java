package dev.sugawa.serverunneedglobalip.core.packet;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Converts between {@link Packet} and bytes. Big-endian. */
public final class PacketCodec {
    /** Fixed value of the first 2 bytes. */
    private static final short MAGIC = (short) 0xabcd;

    /** cmd of HELLO. */
    private static final int CMD_HELLO = 0;

    /** cmd of DATA. */
    private static final int CMD_DATA = 1;

    /** cmd of ACK. */
    private static final int CMD_ACK = 2;

    /** cmd of FIN. */
    private static final int CMD_FIN = 3;

    /** PROBE flag of DATA. Accepted from peers that probe the Path MTU, but never sent. */
    private static final int FLAG_PROBE = 0x01;

    /** GAP flag. */
    private static final int FLAG_GAP = 0x02;

    /** Length of HELLO. This is the minimum length of all packets. */
    private static final int HELLO_SIZE = 4;

    /** Length of ACK. */
    private static final int ACK_SIZE = 8;

    /** Length of FIN. */
    private static final int FIN_SIZE = 8;

    /** Length of DATA without the payload. */
    private static final int DATA_HEADER_SIZE = 12;

    private PacketCodec() {}

    /**
     * Converts a packet to bytes. Does not move the position of the payload.
     *
     * @param packet packet to convert
     * @return new buffer. The position is 0 and the limit is the length
     */
    public static ByteBuffer encode(Packet packet) {
        ByteBuffer encoded = packet.accept(new Encoder());
        encoded.flip();
        return encoded;
    }

    /**
     * Converts bytes to a packet. Does not move the position or the limit of the original buffer.
     *
     * @param buffer one packet from the position to the limit
     * @return decoded packet. The payload of Data refers to a part of the original buffer
     * @throws InvalidPacketException if the bytes do not follow the specification
     */
    public static Packet decode(ByteBuffer buffer) throws InvalidPacketException {
        ByteBuffer in = buffer.duplicate().order(ByteOrder.BIG_ENDIAN);
        if (in.remaining() < HELLO_SIZE) {
            throw new InvalidPacketException("too short: " + in.remaining());
        }
        if (in.getShort() != MAGIC) {
            throw new InvalidPacketException("bad magicnum");
        }
        int flags = in.get() & 0xff;
        int cmd = in.get() & 0xff;
        switch (cmd) {
            case CMD_HELLO:
                return decodeHello(in, flags);
            case CMD_DATA:
                return decodeData(in, flags);
            case CMD_ACK:
                return decodeAck(in, flags);
            case CMD_FIN:
                return decodeFin(in, flags);
            default:
                throw new InvalidPacketException("unknown cmd: " + cmd);
        }
    }

    /** Creates a buffer with the header written. */
    private static ByteBuffer header(int size, int cmd, int flags) {
        return ByteBuffer.allocate(size).putShort(MAGIC).put((byte) flags).put((byte) cmd);
    }

    /** Reads HELLO. */
    private static Packet decodeHello(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, 0);
        requireExactRemaining(in, 0);
        return new Packet.Hello();
    }

    /** Reads DATA. */
    private static Packet decodeData(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, FLAG_PROBE | FLAG_GAP);
        if (in.remaining() <= DATA_HEADER_SIZE - HELLO_SIZE) {
            throw new InvalidPacketException("data without payload");
        }
        int seqnum = in.getInt();
        int acknum = in.getInt();
        return new Packet.Data(seqnum, acknum, (flags & FLAG_GAP) != 0, in.slice());
    }

    /** Reads ACK. */
    private static Packet decodeAck(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, FLAG_GAP);
        requireExactRemaining(in, ACK_SIZE - HELLO_SIZE);
        return new Packet.Ack(in.getInt(), (flags & FLAG_GAP) != 0);
    }

    /** Reads FIN. */
    private static Packet decodeFin(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, 0);
        requireExactRemaining(in, FIN_SIZE - HELLO_SIZE);
        return new Packet.Fin(in.getInt());
    }

    /** Rejects flags that are not allowed. */
    private static void requireFlags(int flags, int allowed) throws InvalidPacketException {
        if ((flags & ~allowed) != 0) {
            throw new InvalidPacketException("bad flags: " + flags);
        }
    }

    /** Rejects the packet if the remaining length differs. */
    private static void requireExactRemaining(ByteBuffer in, int size)
            throws InvalidPacketException {
        if (in.remaining() != size) {
            throw new InvalidPacketException("bad length");
        }
    }

    /** Writes each packet type. The position is left at the end. */
    private static final class Encoder implements Packet.Visitor<ByteBuffer> {
        @Override
        public ByteBuffer visitHello(Packet.Hello hello) {
            return header(HELLO_SIZE, CMD_HELLO, 0);
        }

        @Override
        public ByteBuffer visitData(Packet.Data data) {
            ByteBuffer payload = data.payload().duplicate();
            return header(DATA_HEADER_SIZE + payload.remaining(), CMD_DATA, gapFlag(data.gap()))
                    .putInt(data.seqnum())
                    .putInt(data.acknum())
                    .put(payload);
        }

        @Override
        public ByteBuffer visitAck(Packet.Ack ack) {
            return header(ACK_SIZE, CMD_ACK, gapFlag(ack.gap())).putInt(ack.acknum());
        }

        @Override
        public ByteBuffer visitFin(Packet.Fin fin) {
            return header(FIN_SIZE, CMD_FIN, 0).putInt(fin.seqnum());
        }

        /** Returns the GAP flag if there is a gap. */
        private static int gapFlag(boolean gap) {
            return gap ? FLAG_GAP : 0;
        }
    }
}

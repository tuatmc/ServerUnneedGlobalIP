package dev.sugawa.serverunneedglobalip.core.packet;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** {@link Packet}とバイト列の相互変換. ビッグエンディアン. */
public final class PacketCodec {
    /** 先頭2バイトの固定値. */
    private static final short MAGIC = (short) 0xabcd;

    /** HELLOのcmd. */
    private static final int CMD_HELLO = 0;

    /** DATAのcmd. */
    private static final int CMD_DATA = 1;

    /** ACKのcmd. */
    private static final int CMD_ACK = 2;

    /** FINのcmd. */
    private static final int CMD_FIN = 3;

    /** PROBEフラグ. */
    private static final int FLAG_PROBE = 0x01;

    /** GAPフラグ. */
    private static final int FLAG_GAP = 0x02;

    /** HELLOの長さ. 全パケットの最小長. */
    private static final int HELLO_SIZE = 4;

    /** ACKの長さ. */
    private static final int ACK_SIZE = 8;

    /** FINの長さ. */
    private static final int FIN_SIZE = 8;

    /** payloadを除くDATAの長さ. */
    private static final int DATA_HEADER_SIZE = 12;

    private PacketCodec() {}

    /**
     * パケットをバイト列にする. payloadのpositionは動かさない.
     *
     * @param packet 変換するパケット
     * @return 新しいバッファ. positionは0, limitは長さ
     */
    public static ByteBuffer encode(Packet packet) {
        return switch (packet) {
            case Packet.Hello h -> header(HELLO_SIZE, CMD_HELLO, 0).flip();
            case Packet.Data d -> encodeData(d);
            case Packet.Ack a ->
                    header(ACK_SIZE, CMD_ACK, a.gap() ? FLAG_GAP : 0).putInt(a.acknum()).flip();
            case Packet.Fin f -> header(FIN_SIZE, CMD_FIN, 0).putInt(f.seqnum()).flip();
        };
    }

    /**
     * バイト列をパケットにする. 元のバッファのpositionとlimitは動かさない.
     *
     * @param buffer positionからlimitまでが1つのパケット
     * @return デコードしたパケット. Dataのpayloadは元のバッファの一部を指す
     * @throws InvalidPacketException 仕様に合わないとき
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
        return switch (cmd) {
            case CMD_HELLO -> decodeHello(in, flags);
            case CMD_DATA -> decodeData(in, flags);
            case CMD_ACK -> decodeAck(in, flags);
            case CMD_FIN -> decodeFin(in, flags);
            default -> throw new InvalidPacketException("unknown cmd: " + cmd);
        };
    }

    /** ヘッダを書いたバッファを作る. */
    private static ByteBuffer header(int size, int cmd, int flags) {
        return ByteBuffer.allocate(size).putShort(MAGIC).put((byte) flags).put((byte) cmd);
    }

    /** DATAを書く. */
    private static ByteBuffer encodeData(Packet.Data data) {
        int flags = (data.probe() ? FLAG_PROBE : 0) | (data.gap() ? FLAG_GAP : 0);
        ByteBuffer payload = data.payload().duplicate();
        return header(DATA_HEADER_SIZE + payload.remaining(), CMD_DATA, flags)
                .putInt(data.seqnum())
                .putInt(data.acknum())
                .put(payload)
                .flip();
    }

    /** HELLOを読む. */
    private static Packet decodeHello(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, 0);
        requireExactRemaining(in, 0);
        return new Packet.Hello();
    }

    /** DATAを読む. */
    private static Packet decodeData(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, FLAG_PROBE | FLAG_GAP);
        if (in.remaining() <= DATA_HEADER_SIZE - HELLO_SIZE) {
            throw new InvalidPacketException("data without payload");
        }
        int seqnum = in.getInt();
        int acknum = in.getInt();
        return new Packet.Data(
                seqnum, acknum, (flags & FLAG_PROBE) != 0, (flags & FLAG_GAP) != 0, in.slice());
    }

    /** ACKを読む. */
    private static Packet decodeAck(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, FLAG_GAP);
        requireExactRemaining(in, ACK_SIZE - HELLO_SIZE);
        return new Packet.Ack(in.getInt(), (flags & FLAG_GAP) != 0);
    }

    /** FINを読む. */
    private static Packet decodeFin(ByteBuffer in, int flags) throws InvalidPacketException {
        requireFlags(flags, 0);
        requireExactRemaining(in, FIN_SIZE - HELLO_SIZE);
        return new Packet.Fin(in.getInt());
    }

    /** 許可していないフラグを拒否する. */
    private static void requireFlags(int flags, int allowed) throws InvalidPacketException {
        if ((flags & ~allowed) != 0) {
            throw new InvalidPacketException("bad flags: " + flags);
        }
    }

    /** 残りの長さが違えば拒否する. */
    private static void requireExactRemaining(ByteBuffer in, int size)
            throws InvalidPacketException {
        if (in.remaining() != size) {
            throw new InvalidPacketException("bad length");
        }
    }
}

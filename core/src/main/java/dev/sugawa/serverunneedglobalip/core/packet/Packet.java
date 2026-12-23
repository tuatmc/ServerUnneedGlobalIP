package dev.sugawa.serverunneedglobalip.core.packet;

import java.nio.ByteBuffer;

/** Sug packet. */
public sealed interface Packet {

    /** Packet that establishes a connection. */
    record Hello() implements Packet {}

    /**
     * Packet that carries data.
     *
     * @param seqnum byte position of the start of the payload
     * @param acknum next byte position after the received data
     * @param probe whether this is a Path MTU probe (DATAANDPROBE)
     * @param gap whether the receiving side has a gap
     * @param payload data of at least 1 byte
     */
    record Data(int seqnum, int acknum, boolean probe, boolean gap, ByteBuffer payload)
            implements Packet {}

    /**
     * Notification of the received position.
     *
     * @param acknum next byte position after the received data
     * @param gap whether the receiving side has a gap
     */
    record Ack(int acknum, boolean gap) implements Packet {}

    /**
     * Notification of the end of sending.
     *
     * @param seqnum next byte position after the last DATA
     */
    record Fin(int seqnum) implements Packet {}
}

package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;

/** 制限時間内にNtfyから何も届かなかった. */
class NtfyTimeoutException extends SignalingException {
    private static final long serialVersionUID = 1L;

    NtfyTimeoutException(String message) {
        super(message);
    }
}

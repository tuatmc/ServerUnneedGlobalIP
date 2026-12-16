package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/**
 * サーバのみの設定.
 *
 * @param serverIp サーバのLANのIPアドレス.空なら未指定
 * @param serverinfoInterval serverinfoを更新する間隔
 * @param sugPort UDP hole punchingに使うUDPのポート
 * @param httpPort HTTPモードで待ち受けるTCPのポート
 * @param mode シグナリングの方法
 */
public record ServerConfig(
        String serverIp,
        Duration serverinfoInterval,
        int sugPort,
        int httpPort,
        SignalingMode mode) {}

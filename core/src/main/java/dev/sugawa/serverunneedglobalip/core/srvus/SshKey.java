package dev.sugawa.serverunneedglobalip.core.srvus;

import java.util.Optional;

/**
 * srv.usへの接続に使うSSHの鍵.
 *
 * @param privateKey 秘密鍵のファイルの中身. ログに出してはいけない
 * @param publicKey 公開鍵. 種類とBase64を空白で区切る
 * @param keyToSave 設定のKEYに書く値. KEYが空だったときだけある
 */
public record SshKey(byte[] privateKey, String publicKey, Optional<String> keyToSave) {}

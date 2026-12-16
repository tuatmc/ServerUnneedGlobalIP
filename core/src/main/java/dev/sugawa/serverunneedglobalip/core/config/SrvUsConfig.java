package dev.sugawa.serverunneedglobalip.core.config;

/**
 * SRV_USモードだけで使う設定.
 *
 * @param key SSHの秘密鍵のファイル. 空なら自動で作る
 * @param user GitHubかGitLabのユーザー名. 空でもよい
 * @param typeToGenerate 自動で作る鍵の種類
 */
public record SrvUsConfig(String key, String user, SshKeyType typeToGenerate) {}

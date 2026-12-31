package com.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

@SpringBootApplication
@EnableMongoRepositories(basePackages = {
        "com.backend.repository",
        "com.backend.admin.repository",
        "com.backend.user.repository",
        "com.backend.analytics.repository",
        "com.backend.notification.repository"
})
@EnableJpaRepositories(basePackages = "com.backend.repository.jpa")
public class BackendApplication {

    static {
        // ── 本机 TLS 信任库兜底（Windows 专用，可按需移除）──
        // 现象：安全软件（如 Kaspersky）开启「加密连接扫描」后，会用一张自签根证书
        //       对 HTTPS 做中间人解密。该根证书装在 Windows 系统证书库里，但 JDK 自带的
        //       cacerts 中没有 → Java 访问 https://api.deepseek.com 抛
        //       PKIX path building failed，AI 评分 / 复盘 / 破冰全部 502。
        // 处理：让 JVM 改用 Windows 系统证书库（含安全软件的根证书）。
        // 若已用 keytool 把根证书导入 cacerts，或已关闭加密扫描，可删除本段。
        if (System.getProperty("os.name", "").toLowerCase().contains("windows")
                && System.getProperty("javax.net.ssl.trustStoreType") == null) {
            System.setProperty("javax.net.ssl.trustStoreType", "WINDOWS-ROOT");
        }
    }

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

}

package com.mobile.smartcalling.service.impl;

import com.mobile.smartcalling.config.FtpConfig;
import com.mobile.smartcalling.config.FtpConfigSatisfaction;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.Duration;

@Slf4j
@Service
public class FtpService {

    @Autowired
    private FtpConfig ftpConfig;

    @Autowired
    private FtpConfigSatisfaction ftpConfigSatisfaction;

    public void uploadFile(File file, String remoteFileName) throws IOException {
        upload(file, remoteFileName, ftpConfig.getHost(), ftpConfig.getPort(),
                ftpConfig.getUsername(), ftpConfig.getPassword(), ftpConfig.getRemoteDir(), ftpConfig.isPassiveMode(),
                ftpConfig.getConnectTimeout(), ftpConfig.getDataTimeout());
    }

    public void uploadFileSatisfaction(File file, String remoteFileName) throws IOException {
        upload(file, remoteFileName, ftpConfigSatisfaction.getHost(), ftpConfigSatisfaction.getPort(),
                ftpConfigSatisfaction.getUsername(), ftpConfigSatisfaction.getPassword(),
                ftpConfigSatisfaction.getRemoteDir(), ftpConfigSatisfaction.isPassiveMode(),
                ftpConfigSatisfaction.getConnectTimeout(), ftpConfigSatisfaction.getDataTimeout());
    }

    private void upload(File file, String remoteFileName, String host, int port, String username, String password,
                        String remoteDir, boolean passiveMode, int connectTimeout, int dataTimeout) throws IOException {
        FTPClient ftpClient = new FTPClient();
        ftpClient.setConnectTimeout(connectTimeout);
        ftpClient.setDefaultTimeout(dataTimeout);
        ftpClient.setDataTimeout(Duration.ofMillis(dataTimeout));

        String stage = "CONNECT";
        try {
            ftpClient.connect(host, port);
            requireSuccess(FTPReply.isPositiveCompletion(ftpClient.getReplyCode()));

            stage = "LOGIN";
            requireSuccess(ftpClient.login(username, password));

            stage = "TYPE";
            requireSuccess(ftpClient.setFileType(FTP.BINARY_FILE_TYPE));
            if (passiveMode) {
                ftpClient.enterLocalPassiveMode();
            }

            if (remoteDir != null && !remoteDir.isEmpty()) {
                stage = "CWD";
                // 只有切换到指定目录后才能上传，避免文件落到登录目录。
                requireSuccess(ftpClient.changeWorkingDirectory(remoteDir));
            }

            stage = "STOR";
            try (FileInputStream input = new FileInputStream(file)) {
                requireSuccess(ftpClient.storeFile(remoteFileName, input));
            }
            log.info("文件上传成功: {} | 目录: {} | FTP回复码: {}", remoteFileName, remoteDir, ftpClient.getReplyCode());
        } catch (IOException e) {
            String reply = ftpClient.getReplyString();
            throw new IOException(String.format(
                    "FTP 操作失败 [阶段=%s, 服务器=%s:%d, 用户=%s, 目录=%s, 文件=%s, 最后回复码=%s, 回复=%s, 错误=%s]",
                    stage, host, port, username, remoteDir, remoteFileName,
                    ftpClient.getReplyCode() > 0 ? ftpClient.getReplyCode() : "-",
                    redact(reply, password), redact(e.getMessage(), password)));
        } finally {
            if (ftpClient.isConnected()) {
                try {
                    ftpClient.disconnect();
                } catch (IOException e) {
                    log.warn("关闭FTP连接失败，服务器={}:{}, 错误={}", host, port, redact(e.getMessage(), password));
                }
            }
        }
    }

    private void requireSuccess(boolean success) throws IOException {
        if (!success) {
            throw new IOException("服务器拒绝命令");
        }
    }

    private String redact(String message, String password) {
        if (message == null) {
            return "-";
        }
        String safe = password == null || password.isEmpty() ? message : message.replace(password, "[REDACTED]");
        return safe.replace('\r', ' ').replace('\n', ' ').trim();
    }
}

package com.mobile.smartcalling.service.impl;

import com.mobile.smartcalling.common.TaskTypeEnum;
import com.mobile.smartcalling.dao.RemoteCallResultDao;
import com.mobile.smartcalling.entity.RemoteCallResult;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.ibatis.cursor.Cursor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class CsvExportService {

    @Autowired
    private FtpService ftpService;

    @Autowired
    private RemoteCallResultDao remoteCallResultDao;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static final DateTimeFormatter HOUR_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHH");
    private static final DateTimeFormatter EXPORT_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.of("Asia/Shanghai"));
    private static final CSVFormat RESULT_EXPORT_FORMAT = CSVFormat.DEFAULT.builder().setHeader(
            "id", "phone_num", "order_id", "customer_account", "call_date", "task", "city",
            "tag1", "tag2", "tag3", "tag4", "tag5", "tag6", "tag7", "tag8", "tag9", "tag10", "tag11",
            "call_time", "is_arrive", "line_status", "arrive_time", "create_time").build();

    @Transactional(readOnly = true)
    public Map<String, Object> exportPoorQualityDispatch(Path directory, LocalDate startDate) throws IOException {
        String startTime = startDate + " 00:00:00";
        Path file = Files.createTempFile(directory, "poor_quality_dispatch_" + startDate + "_", ".csv");
        long rows = 0;
        // Keep the MyBatis session open until the cursor has been fully consumed.
        try (Cursor<RemoteCallResult> results = remoteCallResultDao.scanForExport(startTime, "%质差派单%");
             BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, RESULT_EXPORT_FORMAT)) {
            for (RemoteCallResult row : results) {
                String createTime = row.getCreateTime() == null ? null
                        : EXPORT_TIME_FORMATTER.format(row.getCreateTime().toInstant());
                printer.printRecord(row.getId(), row.getPhoneNum(), row.getOrderId(), row.getCustomerAccount(),
                        row.getCallDate(), row.getTask(), row.getCity(), row.getTag1(), row.getTag2(), row.getTag3(),
                        row.getTag4(), row.getTag5(), row.getTag6(), row.getTag7(), row.getTag8(), row.getTag9(),
                        row.getTag10(), row.getTag11(), row.getCallTime(), row.getIsArrive(), row.getLineStatus(),
                        row.getArriveTime(), createTime);
                rows++;
            }
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("path", file.toAbsolutePath().toString());
        result.put("rows", rows);
        return result;
    }

    /**
     * 生成CSV文件并上传到FTP
     */
    public void exportAndUploadCsv(List<RemoteCallResult> dataList, TaskTypeEnum taskType) throws IOException {
        if (dataList == null || dataList.isEmpty()) {
            log.warn("任务类型 {} 没有数据，跳过生成", taskType.getChineseName());
            return;
        }

        String dateStr = LocalDate.now().format(DATE_FORMATTER);
        String fileName = String.format("%s_%s.csv", taskType.getFilePrefix(), dateStr);

        // 构建csv文件
        File tempFile = File.createTempFile("csv_", ".csv");
        try (FileOutputStream fos = new FileOutputStream(tempFile);
             OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(osw, CSVFormat.DEFAULT.builder()
                     .setHeader(getHeaders(taskType))
                     .build())) {

            // 写入数据
            for (RemoteCallResult record : dataList) {
                printer.printRecord(getRowData(record, taskType));
            }
            printer.flush();
        }

        try {
            ftpService.uploadFile(tempFile, fileName);
        } catch (IOException e) {
            log.warn("FTP 上传失败，已保留本地 CSV: {}", tempFile.getAbsolutePath());
            throw e;
        }
        log.info("成功生成并上传CSV文件: {}", fileName);

        // 删除临时文件
        if (!tempFile.delete()) {
            log.warn("临时文件删除失败: {}", tempFile.getAbsolutePath());
        }
    }

    public void exportAndUploadCsvSatisfaction(List<RemoteCallResult> dataList, TaskTypeEnum taskType) throws IOException {
        if (dataList == null || dataList.isEmpty()) {
            log.warn("任务类型 {} 没有数据，跳过生成", taskType.getChineseName());
            return;
        }

        String dateStr = LocalDateTime.now().format(HOUR_FORMATTER);
        String fileName = String.format("%s_%s.csv", taskType.getFilePrefix(), dateStr);

        File tempFile = File.createTempFile("csv_", ".csv");
        try (FileOutputStream fos = new FileOutputStream(tempFile);
             OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(osw, CSVFormat.DEFAULT.builder()
                     .setHeader(getHeaders(taskType))
                     .build())) {

            for (RemoteCallResult record : dataList) {
                printer.printRecord(getRowData(record, taskType));
            }
            printer.flush();
        }

        try {
            ftpService.uploadFileSatisfaction(tempFile, fileName);
        } catch (IOException e) {
            log.warn("FTP 上传失败，已保留本地 CSV: {}", tempFile.getAbsolutePath());
            throw e;
        }
        log.info("成功生成并上传CSV文件: {}", fileName);

        if (!tempFile.delete()) {
            log.warn("临时文件删除失败: {}", tempFile.getAbsolutePath());
        }
    }


    /**
     * 获取CSV表头
     */
    private String[] getHeaders(TaskTypeEnum taskType) {
        switch (taskType) {
            case INSTALLATION_NINGBO:
                return new String[]{
                    "task", "city", "order_id", "customer_account",
                    "line_status", "call_date", "tag1", "tag2", "tag3", "tag4","arrive_time"
                };
            case INSTALLATION_OTHER:
                return new String[]{
                    "task", "city", "order_id", "customer_account",
                    "line_status", "call_date", "tag1", "tag3", "tag4", "tag5"
                };
            case POOR_QUALITY_DISPATCH:
                return new String[]{
                    "task", "city", "order_id", "customer_account",
                    "line_status", "call_date", "is_arrive", "arrive_time"
                };
            case POOR_QUALITY_REPAIR:
                return new String[]{
                    "task", "city", "order_id", "customer_account",
                    "line_status", "call_date", "tag1", "tag4", "tag5", "tag6"
                };
            case POOR_QUALITY_REPAIR_NOT_VISIT:
                return new String[]{
                    "task", "city", "order_id", "customer_account",
                    "line_status", "call_date", "tag1", "tag6", "tag7", "tag8"
                };
            case SATISFACTION_SURVEY_FOLLOW_UP_DD:
                return new String[]{
                        "task", "city", "order_id", "customer_account",
                        "line_status", "call_date", "tag1", "tag3", "tag4", "tag5", "tag7", "phone_num"
                };
            default:
                throw new IllegalArgumentException("Unsupported task type: " + taskType);
        }
    }

    /**
     * 获取CSV行数据
     */
    private Object[] getRowData(RemoteCallResult record, TaskTypeEnum taskType) {
        switch (taskType) {
            case INSTALLATION_NINGBO:
                return new Object[]{
                    record.getTask(), record.getCity(), record.getOrderId(),
                    record.getCustomerAccount(), record.getLineStatus(),
                    record.getCallDate(), record.getTag1(), record.getTag2(),
                    record.getTag3(), record.getTag4(), record.getArriveTime()
                };
            case INSTALLATION_OTHER:
                return new Object[]{
                    record.getTask(), record.getCity(), record.getOrderId(),
                    record.getCustomerAccount(), record.getLineStatus(),
                    record.getCallDate(), record.getTag1(), record.getTag3(),
                    record.getTag4(), record.getTag5()
                };
            case POOR_QUALITY_DISPATCH:
                return new Object[]{
                    record.getTask(), record.getCity(), record.getOrderId(),
                    record.getCustomerAccount(), record.getLineStatus(),
                    record.getCallDate(), record.getIsArrive(), record.getArriveTime()
                };
            case POOR_QUALITY_REPAIR:
                return new Object[]{
                    record.getTask(), record.getCity(), record.getOrderId(),
                    record.getCustomerAccount(), record.getLineStatus(),
                    record.getCallDate(), record.getTag1(), record.getTag4(),
                    record.getTag5(), record.getTag6()
                };

            case POOR_QUALITY_REPAIR_NOT_VISIT:
                return new Object[]{
                    record.getTask(), record.getCity(), record.getOrderId(),
                    record.getCustomerAccount(), record.getLineStatus(),
                    record.getCallDate(), record.getTag1(), record.getTag6(),
                    record.getTag7(), record.getTag8()
                };
            case SATISFACTION_SURVEY_FOLLOW_UP_DD:
                return new Object[]{
                        record.getTask(), record.getCity(), record.getOrderId(),
                        record.getCustomerAccount(), record.getLineStatus(),
                        record.getCallDate(),
                        record.getTag1(),
                        record.getTag3(),
                        record.getTag4(),
                        record.getTag5(),
                        record.getTag7(),
                        record.getPhoneNum()
                };
            default:
                throw new IllegalArgumentException("Unsupported task type: " + taskType);
        }
    }
}

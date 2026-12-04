package com.mobile.smartcalling.controller;

import com.mobile.smartcalling.dao.TaskPhoneDao;
import com.mobile.smartcalling.dto.RemoteCallResultDto;
import com.mobile.smartcalling.entity.TaskPhone;
import com.mobile.smartcalling.service.IReadCSVService;
import com.mobile.smartcalling.service.UploadCSVService;
import com.mobile.smartcalling.service.UploadDataService;
import com.mobile.smartcalling.service.impl.CallbackServiceimpl;
import com.mobile.smartcalling.service.impl.CsvExportService;
import com.mobile.smartcalling.task.ExistUsersResultTask;
import com.mobile.smartcalling.task.OutboundCallListTask;
import com.mobile.smartcalling.util.FtpUtil;
import com.mobile.smartcalling.util.SftpUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/test")
@Slf4j
@CrossOrigin
@Api(value = "测试接口", tags = {"测试接口"})
public class DemoController {
    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private IReadCSVService readCSVService;

    @Autowired
    private TaskPhoneDao taskPhoneDao;

    @Autowired
    private UploadCSVService uploadCSVService;

    @Autowired
    private UploadDataService uploadDataService;

    @Autowired
    private OutboundCallListTask outboundCallListTask;

    @Autowired
    private ExistUsersResultTask existUsersResultTask;

    @Autowired
    private CallbackServiceimpl callbackServiceimpl;

    @Autowired
    private CsvExportService csvExportService;

    @PostMapping("/exportPoorQualityDispatch")
    @ApiOperation("导出 2026-11-20 之后的质差派单外呼结果到 /tmp")
    public Map<String, Object> exportPoorQualityDispatch(HttpServletRequest request) throws IOException {
        String remoteAddress = request.getRemoteAddr();
        boolean loopback = "127.0.0.1".equals(remoteAddress) || "::1".equals(remoteAddress)
                || "0:0:0:0:0:0:0:1".equals(remoteAddress);
        if (!loopback || request.getHeader("Origin") != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "本接口仅允许在应用服务器上调用");
        }
        return csvExportService.exportPoorQualityDispatch(Paths.get("/tmp"), LocalDate.of(2026, 11, 21));
    }

//    @Autowired
//    private ConfigInfoDao configInfoDao;
//
//
//    @GetMapping("/updateConfigInfo")
//    @ApiOperation("修改配置信息中的xAccessKey和openapiSecret")
//    public void updateConfigInfo(@RequestParam("xAccessKey")String xAccessKey,@RequestParam("openapiSecret")String openapiSecret,
//                                @RequestParam("taskUUID") String taskUUID){
//        ConfigInfo configInfo = new ConfigInfo();
//        configInfo.setOpenApiSecret(openapiSecret);
//        configInfo.setXAccessKey(xAccessKey);
//        configInfo.setTaskUuid(taskUUID);
//        configInfo.setId(1);
//        configInfoDao.updateById(configInfo);
//    }
//
//    @GetMapping("/getCsv")
//    @ApiOperation("测试从服务器下载csv文件,返回文件存储地址")
//    public void getCsv(){
//        String csvPath = readCSVService.getCSVPath();
//        log.info("获取到csvPath{}",csvPath);
//    }
//
//    @GetMapping("/uploadData")
//    @ApiOperation("测试调用外呼系统接口")
//    public void uploadData(String phoneNum){
//        UploadDataList dataList = new UploadDataList();
//        UploadData uploadData = new UploadData();
//        uploadData.setPhoneNum(phoneNum);
//        ArrayList<UploadData> list = new ArrayList<>();
//        list.add(uploadData);
//        dataList.setUploadDataList(list);
//        ConfigInfo configInfo = configInfoDao.selectById(1);
//        String xAccessKey = configInfo.getXAccessKey();
//        String openapiSecret =  configInfo.getOpenApiSecret();
//        String taskUUID = configInfo.getTaskUuid();
//        uploadDataService.UploadData(dataList,taskUUID,xAccessKey,openapiSecret);
//    }
//
    @GetMapping("/getCsvData")
    @ApiOperation("测试读取文件数据获取数据并入库接口")
    public void getCsvData(String filePath){
        List<String> strings = readCSVService.readCsv(filePath);
        for (int i = 0; i < strings.size(); i++) {
            TaskPhone taskPhone = new TaskPhone();
            taskPhone.setPhone(strings.get(i));
            taskPhone.setTaskName("装机单竣工回访-绍兴");
            taskPhoneDao.insert(taskPhone);
        }
    }
//
//
//    @GetMapping("/createDS")
//    @ApiOperation("手动创建指定分区")
//    public void createdDS(@RequestParam(value = "dd") String dd) {
//        //dd为  20241219   格式
//        taskService.acquireCreateDs(dd);
//    }
//
//    @GetMapping("/uploadCsv")
//    @ApiOperation("手动上传指定天的文件")
//    public void uploadCsv(@RequestParam(value = "dd") String dd) {
//        //dd为  20241219   格式
//        uploadCSVService.uploadCSV(dd);
//    }


    @GetMapping("/SftpDownload")
    @ApiOperation("测试sftp拉取文件")
    public String testSftpDownload() {
        Map<String, Object> sftpDetails = new HashMap<>();
        List<Object> fileList = new ArrayList<>();

        Map<String, Object> fileDetails = new HashMap<>();
        //TODO 从你的参数中提取文件名
        fileDetails.put("fileName", "文件名");
        fileList.add(fileDetails);

        // 使用你提供的信息填充SFTP连接细节
        String connectionString = "sftp://dcpp:D8is_F7n61#15@10.76.148.39:21"; // 注意修改为正确的端口3001
        // 这里我们分解connectionString来获取用户名和密码，但实际上SftpUtil不使用这种方式连接
        // 直接根据你提供的信息设置用户名和密码
        sftpDetails.put("Path", "/data1/dcpp/ZXAICL"); // SFTP服务器上的文件路径
        sftpDetails.put("files", fileList);
        sftpDetails.put("userName", "dcpp");
        sftpDetails.put("password", "D8is_F7n61#15");

        try {
            SftpUtil.download(sftpDetails);
            return "Started SFTP download successfully.";
        } catch (Exception e) {
            log.error("Failed to start SFTP download", e);
            return "Failed to start SFTP download: " + e.getMessage();
        }
    }



    @GetMapping("/testDownloadFtp")
    @ApiOperation("测试ftp拉取文件")
    public void testDownloadFtp() {
        log.info("====执行拉取昨天获取外呼清单文件定时任务===");
        Map<String, Object> map = new HashMap<>();
        String connectionString = "ftp://dcpp:D8is_F7n61#15@10.76.148.39:21";
        map.put("ConnectionString",connectionString);
        map.put("userName","dcpp");
        map.put("password","D8is_F7n61#15");
        map.put("Path","/data1/dcpp/ZXAICL/");
        ArrayList<String> files = new ArrayList<>();
        //TODO 从你的参数中提取文件名
//        2025-04-14_OutboundCallList
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        Date date = new Date();
        Date time = DateUtils.addDays(date,-1);
        String ds = sdf.format(time);
        log.info("文件名字===={}_OutboundCallList",ds);
//        files.add("2025-06-27_OutboundCallList.csv");
        files.add(ds + "_OutboundCallList.csv");
        map.put("files",files);
        log.info(map.toString());
        try {
            FtpUtil.downLoad(map);
        } catch (Exception e) {
            log.info("",e);
        }
    }

    @GetMapping("/testUploadFtp")
    @ApiOperation("测试ftp上传文件")
    public void testUploadFtp() {
        FtpUtil.upLoad("10.76.148.39",21,"dcpp","D8is_F7n61#15","usr/local/remotecall/files/test.csv","/data1/dcpp/ZXAICL");
    }

    //手动触发存量维系外呼清单任务(拉取昨日OutboundCallList.csv并逐行调用performanceInfo)
    @GetMapping("/triggerOutboundCallList")
    public String triggerOutboundCallList() {
        log.info("=====================================  手动触发 OutboundCallListTask 开始");
        try {
            outboundCallListTask.execute();
            return "OutboundCallListTask 执行完成，详见日志";
        } catch (Exception e) {
            log.error("手动触发 OutboundCallListTask 失败", e);
            return "OutboundCallListTask 执行失败: " + e.getMessage();
        }
    }

    //手动触发存量维系结果回传任务(查询昨日存量维系数据生成CSV并上传FTP)
    @GetMapping("/triggerExistUsersResult")
    public String triggerExistUsersResult() {
        log.info("=================       手动触发 ExistUsersResultTask开始");
        try {
            existUsersResultTask.execute();
            return "ExistUsersResultTask 执行完成，详见日志";
        } catch (Exception e) {
            log.error("手动触发 ExistUsersResultTask 失败", e);
            return "ExistUsersResultTask 执行失败: " + e.getMessage();
        }
    }

    //手动测试丽水外呼结果上报家客用户精准画像系统
    @GetMapping("/testPortraitReport")
    public String testPortraitReport(@RequestParam(value = "phone", defaultValue = "15100000000") String phone) {
        log.info("========================  测试 uploadPortraitResult, phone={}", phone);
        try {

            RemoteCallResultDto dto = new RemoteCallResultDto();
            dto.setQ1("10");
            dto.setQ2("10");
            dto.setQ3("10");
            dto.setQ4("10");
            dto.setQ5("上网速度慢，看视频卡顿");
            dto.setQ7("是");

            String orderid = "TEST" + System.currentTimeMillis();
            callbackServiceimpl.uploadPortraitResult("存量维系", "丽水", orderid, phone, "TEST_ACCOUNT_001", dto);
            return "已调用 uploadPortraitResult, orderid=" + orderid + "，上报结果看日志";

        } catch (Exception e) {
            log.error("手动测试 uploadPortraitResult 失败", e);
            return "调用失败: " + e.getMessage();
        }
    }

//    @GetMapping("/testCall")
//    @ApiOperation("测试读取文化批量外呼")
//    public void testCall() {
//        readCSVService.getUploadDataList("/usr/local/remotecall/files/2025-06-27_OutboundCallList.csv");
//    }

    
}





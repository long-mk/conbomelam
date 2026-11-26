package com.qlhp.health;

import com.qlhp.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health Check", description = "Kiểm tra trạng thái hoạt động của Backend và kết nối CSDL SQL Server")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final DataSource dataSource;

    @Autowired
    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    @Operation(summary = "Kiểm tra sức khỏe hệ thống (Liveness & Database Connectivity)")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkHealth() {
        Map<String, Object> healthData = new LinkedHashMap<>();
        healthData.put("status", "UP");
        healthData.put("service", "qlthuhocphi-backend");
        healthData.put("version", "v4.0.0");
        healthData.put("timestamp", LocalDateTime.now());

        boolean dbOk = false;
        String dbMessage;
        try (Connection conn = dataSource.getConnection()) {
            if (conn != null && conn.isValid(2)) {
                dbOk = true;
                dbMessage = "Kết nối cơ sở dữ liệu thành công.";
            } else {
                dbMessage = "Kết nối cơ sở dữ liệu không hợp lệ.";
            }
        } catch (Exception e) {
            log.error("Lỗi kết nối cơ sở dữ liệu khi kiểm tra Health: {}", e.getMessage());
            dbMessage = "Không thể kết nối cơ sở dữ liệu.";
        }

        healthData.put("databaseStatus", dbOk ? "CONNECTED" : "DISCONNECTED");
        healthData.put("databaseMessage", dbMessage);

        if (dbOk) {
            return ResponseEntity.ok(ApiResponse.success("Hệ thống hoạt động bình thường", healthData));
        } else {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Hệ thống khởi động nhưng chưa kết nối được CSDL SQL Server", healthData));
        }
    }
}

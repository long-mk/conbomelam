package com.qlhp.student.service;

import com.qlhp.auth.repository.AppUserRepository;
import com.qlhp.common.AppException;
import com.qlhp.teacher.dto.TeacherDtos.NotificationItem;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class StudentNotificationService {
    private final DataSource dataSource;
    private final AppUserRepository users;

    public StudentNotificationService(DataSource dataSource, AppUserRepository users) {
        this.dataSource = dataSource;
        this.users = users;
    }

    private int userId(String username) {
        return users.findByUserNameIgnoreCase(username)
                .map(u -> u.getUserId())
                .orElseThrow(() -> new AppException("Không tìm thấy tài khoản.", HttpStatus.UNAUTHORIZED));
    }

    public List<NotificationItem> getNotifications(String username, String status) {
        int userId = userId(username);
        String filter = status == null || status.isBlank() || "ALL".equalsIgnoreCase(status) ? null : status.toUpperCase(Locale.ROOT);
        if (filter != null && !List.of("READ", "UNREAD").contains(filter))
            throw new AppException("Bộ lọc thông báo không hợp lệ.", HttpStatus.BAD_REQUEST);
        String sql = "SELECT NotificationID,Title,Message,Channel,Status,CreatedAt,ReadAt FROM NOTIFICATION WHERE UserID=? AND (? IS NULL OR Status=?) ORDER BY CreatedAt DESC";
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            p.setString(2, filter);
            p.setString(3, filter);
            try (ResultSet r = p.executeQuery()) {
                List<NotificationItem> out = new ArrayList<>();
                while (r.next()) {
                    out.add(new NotificationItem(r.getLong("NotificationID"), r.getString("Title"), r.getString("Message"),
                            r.getString("Channel"), r.getString("Status"),
                            r.getTimestamp("CreatedAt") == null ? null : r.getTimestamp("CreatedAt").toLocalDateTime(),
                            r.getTimestamp("ReadAt") == null ? null : r.getTimestamp("ReadAt").toLocalDateTime()));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new AppException("Không tải được danh sách thông báo.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public void markRead(String username, long notificationId) {
        int userId = userId(username);
        try (Connection c = dataSource.getConnection()) {
            try (PreparedStatement p = c.prepareStatement("UPDATE NOTIFICATION SET Status='READ',ReadAt=SYSUTCDATETIME() WHERE NotificationID=? AND UserID=? AND Status='UNREAD'")) {
                p.setLong(1, notificationId);
                p.setInt(2, userId);
                if (p.executeUpdate() == 1) return; // vừa đánh dấu đọc thành công
            }
            // 0 dòng bị cập nhật: hay là đã đọc rồi (thành công idempotent) hay không thuộc về user (404).
            try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM NOTIFICATION WHERE NotificationID=? AND UserID=?")) {
                p.setLong(1, notificationId);
                p.setInt(2, userId);
                try (ResultSet r = p.executeQuery()) {
                    if (!r.next()) throw new AppException("Không tìm thấy thông báo của tài khoản.", HttpStatus.NOT_FOUND);
                }
            }
        } catch (SQLException e) {
            throw new AppException("Không thể đánh dấu thông báo đã đọc.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public int markAllRead(String username) {
        int userId = userId(username);
        try (Connection c = dataSource.getConnection();
             PreparedStatement p = c.prepareStatement("UPDATE NOTIFICATION SET Status='READ',ReadAt=SYSUTCDATETIME() WHERE UserID=? AND Status='UNREAD'")) {
            p.setInt(1, userId);
            return p.executeUpdate();
        } catch (SQLException e) {
            throw new AppException("Không thể đánh dấu toàn bộ thông báo đã đọc.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}

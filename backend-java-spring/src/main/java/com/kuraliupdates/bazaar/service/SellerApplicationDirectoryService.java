package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerApplicationDirectoryService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String search, String status) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String state = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        StringBuilder sql = new StringBuilder(
                "SELECT APPLICATION_ID,OWNER_NAME,EMAIL,PHONE,SHOP_NAME,STATUS,ASSIGNED_TO,UPDATED_AT FROM SELLER_APPLICATIONS WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (!state.isBlank()) {
            sql.append(" AND STATUS=?");
            args.add(state);
        }
        if (!term.isBlank()) {
            sql.append(" AND (LOWER(OWNER_NAME) LIKE ? OR LOWER(EMAIL) LIKE ? OR LOWER(SHOP_NAME) LIKE ?)");
            String pattern = like(term);
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        sql.append(" ORDER BY UPDATED_AT DESC FETCH FIRST 200 ROWS ONLY");
        return jdbc.query(sql.toString(), (rs, row) -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("applicationId", rs.getString(1));
            result.put("ownerName", rs.getString(2));
            result.put("email", rs.getString(3));
            result.put("phone", rs.getString(4));
            result.put("shopName", rs.getString(5));
            result.put("status", rs.getString(6));
            result.put("assignedTo", rs.getString(7));
            result.put("updatedAt", rs.getTimestamp(8));
            return result;
        }, args.toArray());
    }

    private static String like(String value) {
        return "%" + value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}

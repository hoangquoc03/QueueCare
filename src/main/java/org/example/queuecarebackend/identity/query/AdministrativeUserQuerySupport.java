package org.example.queuecarebackend.identity.query;

import org.example.queuecarebackend.common.exception.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AdministrativeUserQuerySupport {
    private static final Set<String> SORTABLE_FIELDS = Set.of(
            "id",
            "email",
            "fullName",
            "phone",
            "status",
            "adminScope",
            "organizationId",
            "facilityId",
            "createdAt",
            "updatedAt"
    );

    private AdministrativeUserQuerySupport() {
    }

    public static Pageable fromRawParameters(
            String[] pageValues,
            String[] sizeValues,
            String[] sortValues
    ) {
        int page = parseInteger(pageValues, 0, "page");
        int size = parseInteger(sizeValues, 20, "size");
        if (page < 0 || size < 1 || size > 100) {
            throw invalidQuery("page hoặc size không hợp lệ");
        }

        return validate(PageRequest.of(page, size, parseSort(sortValues)));
    }

    public static Pageable validate(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            throw invalidQuery("Yêu cầu phân trang hợp lệ");
        }
        if (pageable.getPageNumber() < 0
                || pageable.getPageSize() < 1
                || pageable.getPageSize() > 100
                || pageable.getOffset() > Integer.MAX_VALUE) {
            throw invalidQuery("page hoặc size vượt giới hạn hỗ trợ");
        }

        List<Sort.Order> orders = pageable.getSort().toList();
        if (orders.isEmpty()) {
            orders = List.of(Sort.Order.asc("createdAt"));
        }

        Set<String> seenFields = new HashSet<>();
        List<Sort.Order> stableOrders = new ArrayList<>();
        for (Sort.Order order : orders) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())
                    || order.isIgnoreCase()
                    || order.getNullHandling() != Sort.NullHandling.NATIVE
                    || !seenFields.add(order.getProperty())) {
                throw invalidQuery("sort không được hỗ trợ");
            }
            stableOrders.add(order);
        }
        if (!seenFields.contains("id")) {
            stableOrders.add(Sort.Order.asc("id"));
        }

        return PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(stableOrders)
        );
    }

    private static int parseInteger(String[] values, int defaultValue, String parameterName) {
        if (values == null || values.length == 0) {
            return defaultValue;
        }
        if (values.length != 1) {
            throw invalidQuery("Chỉ chấp nhận một giá trị " + parameterName);
        }
        try {
            return Integer.parseInt(values[0]);
        } catch (NumberFormatException exception) {
            throw invalidQuery(parameterName + " phải là số nguyên");
        }
    }

    private static Sort parseSort(String[] values) {
        if (values == null || values.length == 0) {
            return Sort.by(Sort.Order.asc("createdAt"));
        }

        List<Sort.Order> orders = new ArrayList<>();
        Set<String> seenFields = new HashSet<>();
        for (String value : values) {
            String[] parts = value.split(",", -1);
            if (parts.length < 1 || parts.length > 2) {
                throw invalidQuery("sort không đúng định dạng");
            }
            String field = parts[0].trim();
            if (field.isEmpty() || !SORTABLE_FIELDS.contains(field) || !seenFields.add(field)) {
                throw invalidQuery("sort không được hỗ trợ");
            }

            String directionValue = parts.length == 1
                    ? "asc"
                    : parts[1].trim().toLowerCase(Locale.ROOT);
            Sort.Direction direction = switch (directionValue) {
                case "asc" -> Sort.Direction.ASC;
                case "desc" -> Sort.Direction.DESC;
                default -> throw invalidQuery("sort direction chỉ nhận asc hoặc desc");
            };
            orders.add(new Sort.Order(direction, field));
        }
        return Sort.by(orders);
    }

    private static BusinessException invalidQuery(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}

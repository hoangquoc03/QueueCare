package org.example.queuecarebackend.common.persistence;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Objects;

public final class DiscoveryQuerySupport {
    private DiscoveryQuerySupport() {
    }

    public static String containsPattern(String value, int maximumLength) {
        if (value == null) {
            return null;
        }

        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maximumLength) {
            throw new InvalidDiscoveryQueryException("Search value exceeds maximum length");
        }

        String escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    public static String singleValue(List<String> values, String parameterName) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        if (values.size() != 1) {
            throw new InvalidDiscoveryQueryException(
                    "Only one value is supported for " + parameterName
            );
        }
        return values.get(0);
    }

    public static Pageable fromRawParameters(
            List<String> pageValues,
            List<String> sizeValues,
            List<String> sortValues
    ) {
        int page = parseInteger(pageValues, 0);
        int size = parseInteger(sizeValues, 20);
        validatePagination(page, size);

        Sort.Direction direction = parseSort(sortValues);
        return PageRequest.of(page, size, Sort.by(direction, "name"));
    }

    public static Pageable withStableNameSort(Pageable pageable) {
        Objects.requireNonNull(pageable, "pageable");
        if (pageable.isUnpaged()) {
            throw new InvalidDiscoveryQueryException("Discovery queries require pagination");
        }
        validatePagination(pageable.getPageNumber(), pageable.getPageSize());

        List<Sort.Order> orders = pageable.getSort().toList();
        Sort.Direction nameDirection = Sort.Direction.ASC;
        if (!orders.isEmpty()) {
            if (orders.size() != 1
                    || !"name".equals(orders.get(0).getProperty())
                    || orders.get(0).isIgnoreCase()
                    || orders.get(0).getNullHandling() != Sort.NullHandling.NATIVE) {
                throw new InvalidDiscoveryQueryException("Only name sorting is supported");
            }
            nameDirection = orders.get(0).getDirection();
        }

        Sort stableSort = Sort.by(
                new Sort.Order(nameDirection, "name"),
                Sort.Order.asc("id")
        );
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), stableSort);
    }

    private static int parseInteger(List<String> values, int defaultValue) {
        if (values == null || values.isEmpty()) {
            return defaultValue;
        }
        if (values.size() != 1) {
            throw new InvalidDiscoveryQueryException("Invalid discovery pagination");
        }
        try {
            return Integer.parseInt(values.get(0));
        } catch (NumberFormatException exception) {
            throw new InvalidDiscoveryQueryException("Invalid discovery pagination");
        }
    }

    private static Sort.Direction parseSort(List<String> values) {
        if (values == null || values.isEmpty()) {
            return Sort.Direction.ASC;
        }
        if (values.size() != 1) {
            throw new InvalidDiscoveryQueryException("Only one sort value is supported");
        }
        return switch (values.get(0)) {
            case "name,asc" -> Sort.Direction.ASC;
            case "name,desc" -> Sort.Direction.DESC;
            default -> throw new InvalidDiscoveryQueryException("Only name,asc and name,desc sorting are supported");
        };
    }

    private static void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidDiscoveryQueryException("Invalid discovery pagination");
        }
    }
}

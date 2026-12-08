package vn.nextech.controller;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import vn.nextech.model.AdminCustomerRow;
import vn.nextech.model.Product;
import vn.nextech.model.ShopOrder;
import vn.nextech.repository.AdminAnalyticsRepository;
import vn.nextech.repository.AdminCustomerRepository;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.ShopRepository;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

@Controller
@RequestMapping("/quan-tri/xuat-excel")
public class AdminExportController {
    private static final String XLSX =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final DateTimeFormatter DATE_TIME =
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final OrderRepository orders;
    private final AdminCustomerRepository customers;
    private final ShopRepository products;
    private final AdminAnalyticsRepository analytics;

    public AdminExportController(
            OrderRepository orders,
            AdminCustomerRepository customers,
            ShopRepository products,
            AdminAnalyticsRepository analytics) {
        this.orders = orders;
        this.customers = customers;
        this.products = products;
        this.analytics = analytics;
    }

    @GetMapping("/don-hang")
    public ResponseEntity<byte[]> exportOrders(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "all") String paymentMethod,
            @RequestParam(defaultValue = "all") String paymentStatus,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (q.length() > 100) q = q.substring(0, 100);
        if (!List.of("all", "CHO_XAC_NHAN", "DA_XAC_NHAN", "DANG_GIAO",
                "HOAN_TAT", "DA_HUY").contains(status)) status = "all";
        if (!List.of("all", "COD", "CHUYEN_KHOAN").contains(paymentMethod)) {
            paymentMethod = "all";
        }
        if (!List.of("all", "CHUA_THANH_TOAN", "CHO_KIEM_TRA",
                "DA_THANH_TOAN").contains(paymentStatus)) paymentStatus = "all";

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            LocalDate swap = fromDate;
            fromDate = toDate;
            toDate = swap;
        }

        LocalDateTime from = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime to = toDate == null ? null : toDate.plusDays(1).atStartOfDay();
        List<ShopOrder> rows = orders.searchAdmin(
            q,
            "all".equals(status) ? null : status,
            "all".equals(paymentMethod) ? null : paymentMethod,
            "all".equals(paymentStatus) ? null : paymentStatus,
            from, to, 50000, 0
        );

        return workbook("nextech-don-hang.xlsx", wb -> {
            Sheet sheet = wb.createSheet("Don hang");
            ExcelStyles styles = createStyles(wb);
            header(sheet, styles,
                "Mã đơn", "Ngày đặt", "Người nhận", "Điện thoại", "Địa chỉ",
                "Tổng tiền (VND)", "Thanh toán", "TT thanh toán", "Trạng thái");

            int i = 1;
            for (ShopOrder o : rows) {
                Row r = sheet.createRow(i++);
                text(r, 0, o.code());
                text(r, 1, o.createdAt().format(DATE_TIME));
                text(r, 2, o.customerName());
                text(r, 3, o.phone());
                text(r, 4, o.address());
                number(r, 5, o.total());
                text(r, 6, o.paymentMethod());
                text(r, 7, o.paymentStatus());
                text(r, 8, o.status());
            }

            applyBodyStyles(sheet, styles, 1, 9, 5);
            finishSheet(sheet, 9);
            widths(sheet, 9);
        });
    }

    @GetMapping("/khach-hang")
    public ResponseEntity<byte[]> exportCustomers(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String status) {

        if (q.length() > 100) q = q.substring(0, 100);
        Boolean active = "active".equals(status) ? Boolean.TRUE
            : "locked".equals(status) ? Boolean.FALSE : null;
        List<AdminCustomerRow> rows = customers.search(q, active, 50000, 0);

        return workbook("nextech-khach-hang.xlsx", wb -> {
            Sheet sheet = wb.createSheet("Khach hang");
            ExcelStyles styles = createStyles(wb);
            header(sheet, styles,
                "ID", "Họ tên", "Email", "Điện thoại", "Ngày sinh",
                "Ngày đăng ký", "Trạng thái");

            int i = 1;
            for (AdminCustomerRow a : rows) {
                Row r = sheet.createRow(i++);
                number(r, 0, a.id());
                text(r, 1, a.fullName());
                text(r, 2, a.email());
                text(r, 3, a.phone());
                text(r, 4, a.birthDate() == null ? "" : a.birthDate().toString());
                text(r, 5, a.createdAt().format(DATE_TIME));
                text(r, 6, a.active() ? "Hoạt động" : "Đã khóa");
            }

            applyBodyStyles(sheet, styles, 1, 7);
            finishSheet(sheet, 7);
            widths(sheet, 7);
        });
    }

    @GetMapping("/san-pham")
    public ResponseEntity<byte[]> exportProducts() {
        List<Product> rows = products.allAdmin();

        return workbook("nextech-san-pham-ton-kho.xlsx", wb -> {
            Sheet sheet = wb.createSheet("San pham");
            ExcelStyles styles = createStyles(wb);
            header(sheet, styles,
                "ID", "Mã sản phẩm", "Tên sản phẩm", "Danh mục",
                "Giá (VND)", "Tồn kho", "Nổi bật", "Kinh doanh");

            int i = 1;
            for (Product p : rows) {
                Row r = sheet.createRow(i++);
                number(r, 0, p.id());
                text(r, 1, p.sku());
                text(r, 2, p.name());
                text(r, 3, p.categoryName());
                number(r, 4, p.price());
                number(r, 5, p.stock());
                text(r, 6, p.featured() ? "Có" : "Không");
                text(r, 7, p.active() ? "Đang bán" : "Đã ẩn");
            }

            applyBodyStyles(sheet, styles, 1, 8, 4);
            applyStockWarnings(sheet, styles, 1, 5);
            finishSheet(sheet, 8);
            widths(sheet, 8);
        });
    }

    @GetMapping("/doanh-thu")
    public ResponseEntity<byte[]> exportRevenue(
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer categoryId) {

        if (!List.of("DAY", "WEEK", "MONTH", "YEAR").contains(period)) {
            period = "MONTH";
        }
        if (date == null) date = LocalDate.now();

        LocalDate start = switch (period) {
            case "DAY" -> date;
            case "WEEK" -> date.with(DayOfWeek.MONDAY);
            case "YEAR" -> date.withDayOfYear(1);
            default -> date.withDayOfMonth(1);
        };
        LocalDate end = switch (period) {
            case "DAY" -> start.plusDays(1);
            case "WEEK" -> start.plusWeeks(1);
            case "YEAR" -> start.plusYears(1);
            default -> start.plusMonths(1);
        };

        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.atStartOfDay();
        final Integer category = (categoryId != null && categoryId > 0)
            ? categoryId : null;
        final LocalDate selectedDate = date;
        final String selectedPeriod = period;

        return workbook("nextech-doanh-thu.xlsx", wb -> {
            ExcelStyles styles = createStyles(wb);

            Sheet summary = wb.createSheet("Tong quan");
            header(summary, styles, "Chỉ tiêu", "Giá trị");

            Row a = summary.createRow(1);
            text(a, 0, "Kỳ");
            text(a, 1, periodLabel(selectedPeriod, selectedDate));

            Row b = summary.createRow(2);
            text(b, 0, "Doanh thu đơn hoàn tất (VND)");
            number(b, 1, analytics.revenue(from, to, category));

            Row d = summary.createRow(3);
            text(d, 0, "Tổng đơn hàng");
            number(d, 1, analytics.totalOrders(from, to, category));

            Row e = summary.createRow(4);
            text(e, 0, "Đơn đang giao");
            number(e, 1, analytics.ordersByStatus(from, to, category, "DANG_GIAO"));

            Row f = summary.createRow(5);
            text(f, 0, "Đơn hoàn tất");
            number(f, 1, analytics.ordersByStatus(from, to, category, "HOAN_TAT"));

            Row g = summary.createRow(6);
            text(g, 0, "Đơn đã hủy");
            number(g, 1, analytics.ordersByStatus(from, to, category, "DA_HUY"));

            applyBodyStyles(summary, styles, 1, 2, 1);
            styleRow(summary.getRow(2), styles.emphasis, 2);
            summary.getRow(2).getCell(1).setCellStyle(styles.money);
            styleRow(summary.getRow(5), styles.success, 2);
            summary.getRow(5).getCell(1).setCellStyle(styles.successNumber);
            finishSheet(summary, 2);
            widths(summary, 2);

            Sheet productSheet = wb.createSheet("San pham ban chay");
            header(productSheet, styles,
                "Sản phẩm", "Danh mục", "Số lượng bán",
                "Doanh thu hoàn tất (VND)");

            int i = 1;
            for (var p : analytics.bestSellingProducts(from, to, category)) {
                Row r = productSheet.createRow(i++);
                text(r, 0, p.name());
                text(r, 1, p.category());
                number(r, 2, p.quantity());
                number(r, 3, p.revenue());
            }

            applyBodyStyles(productSheet, styles, 1, 4, 3);
            finishSheet(productSheet, 4);
            widths(productSheet, 4);
        });
    }

    private static String periodLabel(String period, LocalDate date) {
        return switch (period) {
            case "DAY" -> "Ngày " + date;
            case "WEEK" -> "Tuần chứa ngày " + date;
            case "YEAR" -> "Năm " + date.getYear();
            default -> "Tháng " + date.getMonthValue() + "/" + date.getYear();
        };
    }

    private ResponseEntity<byte[]> workbook(
            String filename,
            Consumer<Workbook> writer) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            writer.accept(workbook);
            workbook.write(out);

            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(XLSX))
                .body(out.toByteArray());

        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo tệp Excel.", ex);
        }
    }

    private static ExcelStyles createStyles(Workbook wb) {
        CellStyle header = filledStyle(wb, IndexedColors.DARK_BLUE.getIndex(),
            IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.CENTER);
        CellStyle body = filledStyle(wb, IndexedColors.WHITE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), false, HorizontalAlignment.LEFT);
        CellStyle alternate = filledStyle(wb, IndexedColors.PALE_BLUE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), false, HorizontalAlignment.LEFT);
        CellStyle number = filledStyle(wb, IndexedColors.WHITE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), false, HorizontalAlignment.RIGHT);
        CellStyle numberAlternate = filledStyle(wb, IndexedColors.PALE_BLUE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), false, HorizontalAlignment.RIGHT);
        CellStyle money = filledStyle(wb, IndexedColors.LIGHT_ORANGE.getIndex(),
            IndexedColors.DARK_RED.getIndex(), true, HorizontalAlignment.RIGHT);
        CellStyle success = filledStyle(wb, IndexedColors.LIGHT_GREEN.getIndex(),
            IndexedColors.DARK_GREEN.getIndex(), true, HorizontalAlignment.CENTER);
        CellStyle successNumber = filledStyle(wb, IndexedColors.LIGHT_GREEN.getIndex(),
            IndexedColors.DARK_GREEN.getIndex(), true, HorizontalAlignment.RIGHT);
        CellStyle warning = filledStyle(wb, IndexedColors.LIGHT_YELLOW.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), true, HorizontalAlignment.CENTER);
        CellStyle danger = filledStyle(wb, IndexedColors.ROSE.getIndex(),
            IndexedColors.DARK_RED.getIndex(), true, HorizontalAlignment.CENTER);
        CellStyle info = filledStyle(wb, IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), true, HorizontalAlignment.CENTER);
        CellStyle emphasis = filledStyle(wb, IndexedColors.LIGHT_ORANGE.getIndex(),
            IndexedColors.DARK_BLUE.getIndex(), true, HorizontalAlignment.LEFT);

        short integerFormat = wb.createDataFormat().getFormat("#,##0");
        number.setDataFormat(integerFormat);
        numberAlternate.setDataFormat(integerFormat);
        money.setDataFormat(integerFormat);
        successNumber.setDataFormat(integerFormat);

        return new ExcelStyles(
            header, body, alternate, number, numberAlternate, money,
            success, successNumber, warning, danger, info, emphasis
        );
    }

    private static CellStyle filledStyle(
            Workbook wb,
            short fillColor,
            short fontColor,
            boolean bold,
            HorizontalAlignment alignment) {
        CellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(fillColor);
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setBorderLeft(BorderStyle.THIN);
        style.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setBorderRight(BorderStyle.THIN);
        style.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setAlignment(alignment);
        style.setWrapText(true);

        Font font = wb.createFont();
        font.setFontName("Aptos");
        font.setFontHeightInPoints((short) 10);
        font.setBold(bold);
        font.setColor(fontColor);
        style.setFont(font);
        return style;
    }

    private static void header(Sheet sheet, ExcelStyles styles, String... labels) {
        Row row = sheet.createRow(0);
        row.setHeightInPoints(30);
        for (int i = 0; i < labels.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(labels[i]);
            cell.setCellStyle(styles.header);
        }
        sheet.createFreezePane(0, 1);
        sheet.setDisplayGridlines(false);
        sheet.setZoom(90);
    }

    private static void applyBodyStyles(
            Sheet sheet,
            ExcelStyles styles,
            int firstDataRow,
            int columns,
            int... moneyColumns) {
        for (int rowIndex = firstDataRow; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) continue;
            row.setHeightInPoints(23);

            boolean alternate = (rowIndex - firstDataRow) % 2 == 1;
            for (int column = 0; column < columns; column++) {
                Cell cell = row.getCell(column);
                if (cell == null) continue;

                if (contains(moneyColumns, column)) {
                    cell.setCellStyle(styles.money);
                    continue;
                }

                if (cell.getCellType() == CellType.NUMERIC) {
                    cell.setCellStyle(alternate
                        ? styles.numberAlternate : styles.number);
                    continue;
                }

                CellStyle status = statusStyle(cell, styles);
                if (status != null) {
                    cell.setCellStyle(status);
                } else {
                    cell.setCellStyle(alternate ? styles.alternate : styles.body);
                }
            }
        }
    }

    private static CellStyle statusStyle(Cell cell, ExcelStyles styles) {
        if (cell.getCellType() != CellType.STRING) return null;
        String value = cell.getStringCellValue().trim().toUpperCase();

        if (value.equals("HOAN_TAT")
                || value.equals("DA_THANH_TOAN")
                || value.equals("HOẠT ĐỘNG")
                || value.equals("ĐANG BÁN")) {
            return styles.success;
        }
        if (value.equals("DA_HUY")
                || value.equals("TU_CHOI")
                || value.equals("ĐÃ KHÓA")) {
            return styles.danger;
        }
        if (value.startsWith("CHO_")
                || value.equals("CHUA_THANH_TOAN")
                || value.equals("DANG_GIAO")
                || value.equals("DA_XAC_NHAN")) {
            return styles.warning;
        }
        if (value.equals("COD") || value.equals("CHUYEN_KHOAN")) {
            return styles.info;
        }
        return null;
    }

    private static void applyStockWarnings(
            Sheet sheet,
            ExcelStyles styles,
            int firstDataRow,
            int stockColumn) {
        for (int rowIndex = firstDataRow; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) continue;
            Cell stock = row.getCell(stockColumn);
            if (stock == null || stock.getCellType() != CellType.NUMERIC) continue;

            double quantity = stock.getNumericCellValue();
            if (quantity <= 0) {
                stock.setCellStyle(styles.danger);
            } else if (quantity <= 5) {
                stock.setCellStyle(styles.warning);
            }
        }
    }

    private static void styleRow(Row row, CellStyle style, int columns) {
        if (row == null) return;
        for (int column = 0; column < columns; column++) {
            Cell cell = row.getCell(column);
            if (cell != null) cell.setCellStyle(style);
        }
    }

    private static void finishSheet(Sheet sheet, int columns) {
        if (sheet.getLastRowNum() >= 0) {
            sheet.setAutoFilter(new CellRangeAddress(
                0, sheet.getLastRowNum(), 0, columns - 1
            ));
        }
    }

    private static boolean contains(int[] values, int target) {
        for (int value : values) {
            if (value == target) return true;
        }
        return false;
    }

    private static void text(Row row, int column, String value) {
        row.createCell(column).setCellValue(value == null ? "" : value);
    }

    private static void number(Row row, int column, long value) {
        row.createCell(column).setCellValue(value);
    }

    private static void widths(Sheet sheet, int columns) {
        for (int i = 0; i < columns; i++) {
            sheet.autoSizeColumn(i);
            int width = sheet.getColumnWidth(i) + 700;
            sheet.setColumnWidth(i, Math.min(Math.max(width, 3200), 12000));
        }
    }

    private record ExcelStyles(
            CellStyle header,
            CellStyle body,
            CellStyle alternate,
            CellStyle number,
            CellStyle numberAlternate,
            CellStyle money,
            CellStyle success,
            CellStyle successNumber,
            CellStyle warning,
            CellStyle danger,
            CellStyle info,
            CellStyle emphasis) {
    }
}

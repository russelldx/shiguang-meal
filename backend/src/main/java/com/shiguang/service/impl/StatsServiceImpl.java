package com.shiguang.service.impl;

import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.common.DateRanges;
import com.shiguang.domain.dto.StatsDtos;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.UserSetting;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.SettingService;
import com.shiguang.service.StatsService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计：概览、每日、排行、导出。
 *
 * <p>周口径从周一开始；金额以数据库 DECIMAL 为准，展示时保留两位小数。
 * 导出走 Apache POI 生成 xlsx，默认保留半年数据，更早日期用户可自行导出。</p>
 */
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MealRecordMapper mealMapper;
    private final SettingService settingService;

    @Override
    public StatsDtos.StatsVo stats(String preset, LocalDate from, LocalDate to) {
        DateRanges.Range range = resolveRange(preset, from, to);
        long userId = CurrentUser.id();
        BigDecimal amount = nz(mealMapper.sumAmount(userId, range.getFrom(), range.getTo()));
        long count = mealMapper.countMeals(userId, range.getFrom(), range.getTo());
        UserSetting setting = settingService.load(userId);

        BigDecimal budget = setting.getWeeklyBudget();
        Integer percent = null;
        if (budget != null && budget.compareTo(BigDecimal.ZERO) > 0) {
            percent = amount.multiply(BigDecimal.valueOf(100))
                    .divide(budget, 0, RoundingMode.HALF_UP).intValue();
        }
        BigDecimal average = count == 0 ? BigDecimal.ZERO
                : amount.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);

        LocalDate endDisplay = range.getTo().toLocalTime().equals(java.time.LocalTime.MIDNIGHT)
                ? range.getTo().toLocalDate().minusDays(1) : range.getTo().toLocalDate();
        StatsDtos.OverviewVo overview = new StatsDtos.OverviewVo(amount, count, average,
                budget, percent, range.getFrom().toLocalDate(), endDisplay);

        return new StatsDtos.StatsVo(overview, fillDaily(userId, range),
                mealMapper.selectMerchantRank(userId, range.getFrom(), range.getTo(), 5),
                mealMapper.selectMealTypeDist(userId, range.getFrom(), range.getTo()),
                mealMapper.selectTopFoods(userId, range.getFrom(), range.getTo(), 5));
    }

    /** 单日明细：某天的记录与合计。 */
    @Override
    public Map<String, Object> day(LocalDate date) {
        long userId = CurrentUser.id();
        var range = DateRanges.ofDates(date, date);
        List<MealRecord> records = mealMapper.selectRange(userId, range.getFrom(), range.getTo());
        BigDecimal amount = records.stream()
                .map(MealRecord::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", date);
        result.put("amount", amount);
        result.put("count", records.size());
        result.put("records", records.stream().map(r -> Map.of(
                "id", r.getId(),
                "foodName", r.getFoodName(),
                "merchantName", r.getMerchantName(),
                "mealType", r.getMealType(),
                "amount", r.getAmount(),
                "rating", r.getRating() == null ? 0 : r.getRating(),
                "eatenAt", r.getEatenAt().format(TIME))).toList());
        return result;
    }

    /** 导出 xlsx：一次性查出区间记录写入工作簿。 */
    @Override
    public void export(LocalDate from, LocalDate to, HttpServletResponse response) throws IOException {
        DateRanges.Range range = DateRanges.ofDates(from, to);
        long days = java.time.Duration.between(range.getFrom(), range.getTo()).toDays();
        if (days > 732) {
            throw new BizException("一次最多导出两年数据");
        }
        long userId = CurrentUser.id();
        List<MealRecord> records = mealMapper.selectRange(userId, range.getFrom(), range.getTo());
        if (records.size() > 20000) {
            throw new BizException("数据量过大，请缩短导出区间");
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("吃饭记录");
            String[] headers = {"日期", "时间", "餐次", "商户", "菜品", "类型", "口味/组合", "金额", "评分", "备注"};
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_ORANGE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                var cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (MealRecord r : records) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(r.getEatenAt().format(DAY));
                row.createCell(1).setCellValue(r.getEatenAt().format(DateTimeFormatter.ofPattern("HH:mm")));
                row.createCell(2).setCellValue(mealTypeName(r.getMealType()));
                row.createCell(3).setCellValue(r.getMerchantName());
                row.createCell(4).setCellValue(r.getFoodName());
                row.createCell(5).setCellValue("COMBO".equals(r.getFoodKind()) ? "套餐" : "单品");
                row.createCell(6).setCellValue(r.getOptionSummary() == null ? "" : r.getOptionSummary());
                row.createCell(7).setCellValue(r.getAmount() == null ? 0 : r.getAmount().doubleValue());
                row.createCell(8).setCellValue(r.getRating() == null ? 0 : r.getRating());
                row.createCell(9).setCellValue(r.getNote() == null ? "" : r.getNote());
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
                sheet.setColumnWidth(i, Math.min(sheet.getColumnWidth(i) + 512, 12000));
            }

            String filename = "食光记录_" + from + "_" + to + ".xlsx";
            String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition",
                    "attachment; filename=\"records.xlsx\"; filename*=UTF-8''" + encoded);
            workbook.write(response.getOutputStream());
        }
    }

    @Override
    public LocalDate earliestDay() {
        return mealMapper.selectEarliestDay(CurrentUser.id());
    }

    private List<StatsDtos.DailyVo> fillDaily(long userId, DateRanges.Range range) {
        List<StatsDtos.DailyRow> rows = mealMapper.selectDaily(userId, range.getFrom(), range.getTo());
        Map<LocalDate, StatsDtos.DailyRow> byDay = new LinkedHashMap<>();
        for (StatsDtos.DailyRow row : rows) {
            byDay.put(row.getDay(), row);
        }
        List<StatsDtos.DailyVo> result = new ArrayList<>();
        LocalDate cursor = range.getFrom().toLocalDate();
        LocalDate last = range.getTo().toLocalDate();
        if (range.getTo().toLocalTime().equals(java.time.LocalTime.MIDNIGHT)) {
            last = last.minusDays(1);
        }
        while (!cursor.isAfter(last)) {
            StatsDtos.DailyRow row = byDay.get(cursor);
            result.add(new StatsDtos.DailyVo(cursor, cursor.getDayOfWeek().getValue(),
                    row == null || row.getMealCount() == null ? 0 : row.getMealCount(),
                    row == null ? BigDecimal.ZERO : nz(row.getAmount())));
            cursor = cursor.plusDays(1);
        }
        return result;
    }

    private DateRanges.Range resolveRange(String preset, LocalDate from, LocalDate to) {
        if (from != null || to != null) {
            return DateRanges.ofDates(from, to);
        }
        return DateRanges.ofPreset(preset);
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String mealTypeName(Integer type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case 1 -> "早餐";
            case 2 -> "午餐";
            case 3 -> "晚餐";
            case 4 -> "加餐";
            default -> "其他";
        };
    }
}

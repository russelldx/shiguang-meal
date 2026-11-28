package com.shiguang.service;

import com.shiguang.domain.dto.StatsDtos;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

/**
 * 统计：概览、每日、排行、导出。
 */
public interface StatsService {

    StatsDtos.StatsVo stats(String preset, LocalDate from, LocalDate to);

    Map<String, Object> day(LocalDate date);

    void export(LocalDate from, LocalDate to, HttpServletResponse response) throws IOException;

    LocalDate earliestDay();
}

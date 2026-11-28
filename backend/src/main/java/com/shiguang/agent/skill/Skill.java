package com.shiguang.agent.skill;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 一个可插拔的提示词技能：元数据用来选择，正文拼进系统提示词。
 */
@Data
public class Skill {

    private String name;
    private String description;
    private String body;
    private boolean always;
    private List<String> triggers = new ArrayList<>();
}

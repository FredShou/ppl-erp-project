package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Data
@TableName("base_process_vocabulary_option")
public class ProcessVocabularyOption {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Category category;
    @TableField("option_value")
    private String value;
    private String note;
    private Boolean disabled;

    @Getter
    @RequiredArgsConstructor
    public enum Category {
        MACHINE_TYPE("机器类型", 120),
        FABRIC_LEVEL("面料等级", 16),
        PROCESS_GRADE("工序等级", 16);

        private final String label;
        private final int maxLength;
    }
}

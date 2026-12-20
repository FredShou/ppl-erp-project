package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_order")
public class SampleOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sampleOrderNo;
    private String groupName;
    private String orderDate;
    private String season;
    private String code;
    private String styleName;
    private String customer;
    private String agent;
    private String factory;
    private String sampleType;
    private String deliveryDate;
    private String merchandiser;
    private String patternMaker;
    private String currency;
    private String exchangeRate;
    private String patternFinishDate;
    private String sampleFinishDate;
    private String roundNo;
    private String workSeconds;
    private String gst;
    private String laborPrice;
    private String styleNo;
    private String styleJson;
    private String bomItemsJson;
    private String imagesJson;
    private String instructionsJson;
    private String orderStatus;
    private String statusDate;
    private String statusRemark;
    private Integer version;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
}

package com.ppl.erp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ppl.erp.entity.SampleOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface SampleOrderMapper extends BaseMapper<SampleOrder> {

    @Select("SELECT * FROM sample_order WHERE id = #{id} FOR UPDATE")
    SampleOrder selectByIdForUpdate(@Param("id") long id);

    @Update("""
            UPDATE sample_order
            SET sample_order_no = #{entity.sampleOrderNo},
                group_name = #{entity.groupName},
                order_date = #{entity.orderDate},
                season = #{entity.season},
                code = #{entity.code},
                style_name = #{entity.styleName},
                customer = #{entity.customer},
                agent = #{entity.agent},
                factory = #{entity.factory},
                sample_type = #{entity.sampleType},
                delivery_date = #{entity.deliveryDate},
                merchandiser = #{entity.merchandiser},
                pattern_maker = #{entity.patternMaker},
                currency = #{entity.currency},
                exchange_rate = #{entity.exchangeRate},
                pattern_finish_date = #{entity.patternFinishDate},
                sample_finish_date = #{entity.sampleFinishDate},
                round_no = #{entity.roundNo},
                work_seconds = #{entity.workSeconds},
                gst = #{entity.gst},
                labor_price = #{entity.laborPrice},
                style_no = #{entity.styleNo},
                style_json = #{entity.styleJson},
                bom_items_json = #{entity.bomItemsJson},
                images_json = #{entity.imagesJson},
                instructions_json = #{entity.instructionsJson},
                order_status = #{entity.orderStatus},
                status_date = #{entity.statusDate},
                status_remark = #{entity.statusRemark},
                updated_by = #{entity.updatedBy},
                updated_at = #{entity.updatedAt},
                version = #{entity.version}
            WHERE id = #{entity.id} AND version = #{expectedVersion}
            """)
    int updateWithVersion(@Param("entity") SampleOrder entity, @Param("expectedVersion") int expectedVersion);
}

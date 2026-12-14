package com.ppl.erp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ppl.erp.common.BizException;
import com.ppl.erp.dto.SeasonFilter;
import com.ppl.erp.dto.SeasonForm;
import com.ppl.erp.entity.Season;
import com.ppl.erp.mapper.SeasonMapper;
import com.ppl.erp.vo.SeasonPage;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import static com.ppl.erp.service.BaseConfigText.*;

@Service @RequiredArgsConstructor
public class SeasonService {
    private final SeasonMapper mapper;
    public SeasonPage list(SeasonFilter filter, int page, int size) {
        Page<Season> result = mapper.selectPage(new Page<>(page, size), query(filter));
        return new SeasonPage(result.getRecords(), result.getTotal());
    }
    public void create(SeasonForm form) { try { mapper.insert(toEntity(form)); } catch (DuplicateKeyException e) { throw new BizException("季节已存在"); } }
    public void update(long id, SeasonForm form) { Season row=toEntity(form); row.setId(id); try { requireExisting(mapper.updateById(row)); } catch (DuplicateKeyException e) { throw new BizException("季节已存在"); } }
    public void setDisabled(long id, boolean disabled) { requireExisting(mapper.update(Wrappers.<Season>lambdaUpdate().eq(Season::getId,id).set(Season::getDisabled,disabled))); }
    public void delete(long id) { requireExisting(mapper.deleteById(id)); }
    public String export(SeasonFilter filter) { StringBuilder out=new StringBuilder("\uFEFF季节,禁止,最后修改日期\r\n"); for(Season r:mapper.selectList(query(filter))) out.append(csvCell(r.getCode())).append(',').append(r.getDisabled()?"是":"否").append(',').append(r.getUpdatedAt().format(CSV_DATE_FORMAT)).append("\r\n"); return out.toString(); }
    public byte[] exportWorkbook(SeasonFilter filter) throws IOException { try(XSSFWorkbook wb=new XSSFWorkbook(); ByteArrayOutputStream out=new ByteArrayOutputStream()){ Sheet s=wb.createSheet("季节"); String[] h={"季节","禁止","最后修改日期"}; Row hr=s.createRow(0); for(int i=0;i<h.length;i++) hr.createCell(i).setCellValue(h[i]); s.setColumnWidth(0,24*256); s.setColumnWidth(1,12*256); s.setColumnWidth(2,24*256); CellStyle ds=wb.createCellStyle(); ds.setDataFormat(wb.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss")); int i=1; for(Season r:mapper.selectList(query(filter))){Row row=s.createRow(i++); row.createCell(0).setCellValue(r.getCode()); row.createCell(1).setCellValue(r.getDisabled()?"是":"否"); Cell c=row.createCell(2); c.setCellValue(r.getUpdatedAt()); c.setCellStyle(ds);} wb.write(out); return out.toByteArray(); } }
    private static LambdaQueryWrapper<Season> query(SeasonFilter f){ var q=Wrappers.<Season>lambdaQuery(); String k=f.keyword()==null?"":f.keyword().strip(); if(!k.isEmpty()){String p=contains(k); q.apply("code LIKE {0} ESCAPE '!'",p);} return q.eq(f.disabled()!=null,Season::getDisabled,f.disabled()).orderByAsc(Season::getCode); }
    private static Season toEntity(SeasonForm f){Season r=new Season();r.setCode(f.code());r.setDisabled(f.disabled());return r;}
    private static void requireExisting(int n){if(n==0)throw new BizException("该记录已不存在，请刷新列表");}
}

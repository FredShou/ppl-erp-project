package com.ppl.erp.controller;
import com.ppl.erp.common.R; import com.ppl.erp.dto.SeasonFilter; import com.ppl.erp.dto.SeasonForm; import com.ppl.erp.service.SeasonService; import com.ppl.erp.vo.SeasonPage; import io.swagger.v3.oas.annotations.Operation; import io.swagger.v3.oas.annotations.tags.Tag; import jakarta.validation.Valid; import jakarta.validation.constraints.*; import lombok.RequiredArgsConstructor; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import java.nio.charset.StandardCharsets;
@Tag(name="基础配置 · 季节") @RestController @RequiredArgsConstructor @RequestMapping("/api/base-config/seasons") public class SeasonController {
 private static final String XLSX="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; private final SeasonService service;
 @GetMapping public R<SeasonPage> list(@Valid @ModelAttribute SeasonFilter f,@RequestParam(defaultValue="1") @Min(1) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return R.ok(service.list(f,page,size));}
 @PostMapping public R<Void> create(@Valid @RequestBody SeasonForm f){service.create(f);return R.ok();} @PutMapping("/{id}") public R<Void> update(@PathVariable long id,@Valid @RequestBody SeasonForm f){service.update(id,f);return R.ok();}
 @PatchMapping("/{id}/status") public R<Void> status(@PathVariable long id,@Valid @RequestBody StatusForm f){service.setDisabled(id,f.disabled());return R.ok();} @DeleteMapping("/{id}") public R<Void> delete(@PathVariable long id){service.delete(id);return R.ok();}
 @GetMapping(value="/export",produces="text/csv;charset=UTF-8") public ResponseEntity<byte[]> export(@Valid @ModelAttribute SeasonFilter f){return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(service.export(f).getBytes(StandardCharsets.UTF_8));}
 @GetMapping(value="/export.xlsx",produces=XLSX) public ResponseEntity<byte[]> exportWorkbook(@Valid @ModelAttribute SeasonFilter f)throws Exception{return ResponseEntity.ok().contentType(MediaType.parseMediaType(XLSX)).body(service.exportWorkbook(f));}
 public record StatusForm(@NotNull Boolean disabled){}
}

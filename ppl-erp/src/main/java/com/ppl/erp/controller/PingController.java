package com.ppl.erp.controller;

import com.ppl.erp.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "系统")
@RestController
@RequestMapping("/api")
public class PingController {

    @Operation(summary = "连通性测试")
    @GetMapping("/ping")
    public R<String> ping() {
        return R.ok("pong");
    }
}

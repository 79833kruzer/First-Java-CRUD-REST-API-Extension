package com.nazarkoldun.motionstudio.api;

import com.nazarkoldun.motionstudio.api.dto.InfoResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/info")
public class InfoController {

    private final InfoResponse info;

    public InfoController(@Value("${app.info.student-id}") String studentId,
                          @Value("${app.info.name}") String applicationName,
                          @Value("${app.info.version}") String version) {
        this.info = new InfoResponse(studentId, applicationName, version);
    }

    @GetMapping
    public InfoResponse info() {
        return info;
    }
}

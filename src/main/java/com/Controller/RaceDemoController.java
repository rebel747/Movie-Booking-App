package com.scaler.bookMyShow.Controller;

import com.scaler.bookMyShow.DTOs.RaceResult;
import com.scaler.bookMyShow.Service.RaceDemoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RaceDemoController {
    private final RaceDemoService raceDemoService;

    @PostMapping("/api/demo/race")
    public RaceResult race(@RequestParam(name = "locked", defaultValue = "true") boolean locked) {
        return raceDemoService.run(locked);
    }
}

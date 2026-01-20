package io.janbalangue.poc;

import io.janbalangue.bulkhead.BulkheadRejectedException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletionException;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final DemoService demo;

    public ApiController(DemoService demo) {
        this.demo = demo;
    }

    @PostMapping("/submit")
    public ResponseEntity<?> submit(@RequestParam(defaultValue = "1") int n) {
        for (int i = 0; i < n; i++) demo.submitOne();
        return ResponseEntity.ok(Map.of("submitted", n));
    }

    @PostMapping("/cancel/{id}")
    public ResponseEntity<?> cancel(@PathVariable String id) {
        boolean ok = demo.cancel(id);
        return ResponseEntity.ok(Map.of("id", id, "cancelIssued", ok));
    }

    // Optional: a single call that returns “accepted/rejected” synchronously
    @PostMapping("/try-once")
    public ResponseEntity<?> tryOnce() {
        try {
            String id = demo.submitOne();
            return ResponseEntity.ok(Map.of("id", id, "accepted", true));
        } catch (Exception e) {
            Throwable t = (e instanceof CompletionException ce) ? ce.getCause() : e;
            if (t instanceof BulkheadRejectedException) {
                return ResponseEntity.status(429).body(Map.of("accepted", false, "reason", "bulkhead_rejected"));
            }
            return ResponseEntity.status(500).body(Map.of("accepted", false, "reason", "error", "detail", t.toString()));
        }
    }
}

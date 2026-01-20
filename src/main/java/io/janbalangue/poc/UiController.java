package io.janbalangue.poc;

import io.janbalangue.bulkhead.Bulkhead;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class UiController {

    private final DemoService demo;

    public UiController(DemoService demo) {
        this.demo = demo;
    }

    @GetMapping("/")
    public String index(Model model) {
        Bulkhead b = demo.bulkhead();
        Stats s = demo.stats();

        model.addAttribute("limit", b.limit());
        model.addAttribute("available", b.available());
        model.addAttribute("inFlight", b.inFlight());

        model.addAttribute("admitted", s.admitted.sum());
        model.addAttribute("rejected", s.rejected.sum());
        model.addAttribute("releasedSuccess", s.releasedSuccess.sum());
        model.addAttribute("releasedFailure", s.releasedFailure.sum());
        model.addAttribute("releasedCancelled", s.releasedCancelled.sum());
        model.addAttribute("downstreamStarted", s.downstreamStarted.sum());

        model.addAttribute("inflightMap", demo.inFlightSnapshot());
        return "index";
    }

    @PostMapping("/ui/submit")
    public String submit(@RequestParam(defaultValue = "1") int n) {
        for (int i = 0; i < n; i++) demo.submitOne();
        return "redirect:/";
    }

    @PostMapping("/ui/cancel/{id}")
    public String cancel(@PathVariable String id) {
        demo.cancel(id);
        return "redirect:/";
    }
}


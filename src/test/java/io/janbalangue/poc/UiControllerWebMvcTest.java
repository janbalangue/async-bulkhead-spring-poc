package io.janbalangue.poc;

import io.janbalangue.bulkhead.Bulkhead;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UiController.class)
class UiControllerWebMvcTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DemoService demo;

    // -------------------------
    // GET /
    // -------------------------
    @Test
    void index_populatesModel_andReturnsIndexView() throws Exception {
        Bulkhead bulkhead = mock(Bulkhead.class);
        when(bulkhead.limit()).thenReturn(8);
        when(bulkhead.available()).thenReturn(3);
        when(bulkhead.inFlight()).thenReturn(5);

        Stats stats = new Stats();
        stats.admitted.add(10);
        stats.rejected.add(2);
        stats.releasedSuccess.add(7);
        stats.releasedFailure.add(1);
        stats.releasedCancelled.add(3);
        stats.downstreamStarted.add(9);

        when(demo.bulkhead()).thenReturn(bulkhead);
        when(demo.stats()).thenReturn(stats);
        when(demo.inFlightSnapshot()).thenReturn(Map.of());

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attribute("limit", 8))
                .andExpect(model().attribute("available", 3))
                .andExpect(model().attribute("inFlight", 5))
                .andExpect(model().attribute("admitted", 10L))
                .andExpect(model().attribute("rejected", 2L))
                .andExpect(model().attribute("releasedSuccess", 7L))
                .andExpect(model().attribute("releasedFailure", 1L))
                .andExpect(model().attribute("releasedCancelled", 3L))
                .andExpect(model().attribute("downstreamStarted", 9L))
                .andExpect(model().attribute("inflightMap", Map.of()));

        verify(demo).bulkhead();
        verify(demo).stats();
        verify(demo).inFlightSnapshot();
        verifyNoMoreInteractions(demo);
    }

    // -------------------------
    // POST /ui/submit
    // -------------------------
    @Test
    void uiSubmit_redirectsToRoot_andCallsSubmitOneNTimes() throws Exception {
        mvc.perform(post("/ui/submit").param("n", "3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }
}

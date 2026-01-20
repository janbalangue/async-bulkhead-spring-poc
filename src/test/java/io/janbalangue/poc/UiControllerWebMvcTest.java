package io.janbalangue.poc;

import io.janbalangue.bulkhead.BulkheadRejectedException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CompletionException;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ApiController.class)
class ApiControllerWebMvcTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DemoService demo;

    @Test
    void submit_callsSubmitOneNTimes_andReturnsJson() throws Exception {
        when(demo.submitOne()).thenReturn("id-1", "id-2", "id-3");

        mvc.perform(post("/ui/submit").param("n", "3"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.submitted").value(3))
                .andExpect(jsonPath("$.accepted").value(3))
                .andExpect(jsonPath("$.rejected").value(0));

        verify(demo, times(3)).submitOne();
        verifyNoMoreInteractions(demo);
    }

    @Test
    void cancel_returnsWhetherCancelWasIssued() throws Exception {
        when(demo.cancel("abc")).thenReturn(true);

        mvc.perform(post("/ui/cancel/abc"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value("abc"))
                .andExpect(jsonPath("$.cancelIssued").value(true));

        verify(demo).cancel("abc");
        verifyNoMoreInteractions(demo);
    }

    @Test
    void tryOnce_whenAccepted_returns200WithAcceptedTrue() throws Exception {
        when(demo.submitOne()).thenReturn("xyz");

        mvc.perform(post("/api/try-once"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.id").value("xyz"));

        verify(demo).submitOne();
        verifyNoMoreInteractions(demo);
    }

    @Test
    void tryOnce_whenBulkheadRejected_returns429() throws Exception {
        // BulkheadRejectedException is final => requires mockito-inline dependency to mock.
        BulkheadRejectedException bre = mock(BulkheadRejectedException.class);
        when(bre.getMessage()).thenReturn("bulkhead saturated");

        when(demo.submitOne()).thenThrow(new CompletionException(bre));

        mvc.perform(post("/api/try-once"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.reason").value("bulkhead_rejected"));

        verify(demo).submitOne();
        verifyNoMoreInteractions(demo);
    }

    @Test
    void tryOnce_whenOtherError_returns500() throws Exception {
        when(demo.submitOne()).thenThrow(new RuntimeException("boom"));

        mvc.perform(post("/api/try-once"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.reason").value("error"))
                .andExpect(jsonPath("$.detail").exists());

        verify(demo).submitOne();
        verifyNoMoreInteractions(demo);
    }
}

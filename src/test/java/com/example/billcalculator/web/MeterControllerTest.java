package com.example.billcalculator.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MeterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void meterPageRendersWithExistingLayoutAndOfficialLinks() throws Exception {
        mockMvc.perform(get("/meter"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Smart Meter Reading")))
                .andExpect(content().string(containsString("BSES")))
                .andExpect(content().string(containsString("https://www.bsesdelhi.com")))
                .andExpect(content().string(containsString("toggleSeniorMode()")));
    }

    @Test
    void meterPageSupportsHindiLocale() throws Exception {
        mockMvc.perform(get("/meter").param("lang", "hi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("स्मार्ट मीटर रीडिंग")));
    }

    @Test
    void meterPageCalculatesBillFromReadings() throws Exception {
        mockMvc.perform(post("/meter")
                        .param("stateId", "legacy-sample")
                        .param("previousReading", "1200")
                        .param("currentReading", "1450"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasNoErrors("meterForm"))
                .andExpect(content().string(containsString("250 kWh")))
                .andExpect(content().string(containsString("Rs 1152.50")));
    }

    @Test
    void meterPageShowsFriendlyErrorWhenCurrentLowerThanPrevious() throws Exception {
        mockMvc.perform(post("/meter")
                        .param("stateId", "delhi")
                        .param("previousReading", "2000")
                        .param("currentReading", "1800"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cannot be lower")))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void meterPdfDownloadReusesBillPdfService() throws Exception {
        mockMvc.perform(post("/meter/pdf")
                        .param("stateId", "legacy-sample")
                        .param("previousReading", "100")
                        .param("currentReading", "350"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("meter-electricity-bill.pdf")))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().string(containsString("%PDF-")));
    }

    @Test
    void meterApiCalculatesAndValidatesBadInputs() throws Exception {
        mockMvc.perform(post("/api/meter/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "state": "legacy-sample",
                                  "previousReading": 1000,
                                  "currentReading": 1250
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumedUnits").value(250))
                .andExpect(jsonPath("$.bill.totalBill").value(1152.50));

        mockMvc.perform(post("/api/meter/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "state": "delhi",
                                  "previousReading": 1500,
                                  "currentReading": 1200
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("cannot be lower")));
    }

    @Test
    void meterParseOcrApiExtractsReading() throws Exception {
        mockMvc.perform(post("/api/meter/parse-ocr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"kWh 04582.3\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detected").value(true))
                .andExpect(jsonPath("$.reading").value(4582));
    }
}

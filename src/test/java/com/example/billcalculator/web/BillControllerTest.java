package com.example.billcalculator.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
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
class BillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void homePageRendersStatesAndIllustrativeDisclaimer() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Electricity Bill Calculator")))
                .andExpect(content().string(containsString("Illustrative sample - verify with your DISCOM")))
                .andExpect(content().string(containsString("Delhi")))
                .andExpect(content().string(containsString("Maharashtra")))
                .andExpect(content().string(containsString("Karnataka")))
                .andExpect(content().string(containsString("Tamil Nadu")))
                .andExpect(content().string(containsString("West Bengal")));
    }

    @Test
    void hindiLocaleRendersTranslatedHeadings() throws Exception {
        mockMvc.perform(get("/").param("lang", "hi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("भारतीय बिजली बिल कैलकुटर".replace("कैलकुटर", "कैलकुलेटर"))));
    }

    @Test
    void pageCalculateShowsBreakdownForLegacySample250Units() throws Exception {
        mockMvc.perform(post("/calculate")
                        .param("stateId", "legacy-sample")
                        .param("units", "250"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasNoErrors("billForm"))
                .andExpect(content().string(containsString("Rs 1152.50")))
                .andExpect(content().string(containsString("Rs 1050.00")))
                .andExpect(content().string(containsString("Rs 50.00")))
                .andExpect(content().string(containsString("Rs 52.50")));
    }

    @Test
    void pageCalculateSupportsCustomTariffInBrowser() throws Exception {
        mockMvc.perform(post("/calculate")
                        .param("stateId", "custom")
                        .param("units", "150")
                        .param("customFixedChargeType", "FLAT")
                        .param("customFixedCharge", "40.00")
                        .param("customFppcaPaise", "0")
                        .param("customDutyPercent", "0")
                        .param("customMeterRent", "0")
                        .param("customOtherCharges", "0")
                        .param("customFreeUnits", "0")
                        .param("customFlatDiscount", "0")
                        .param("customSlabs[0].name", "0-100")
                        .param("customSlabs[0].units", "100")
                        .param("customSlabs[0].rate", "2.00")
                        .param("customSlabs[1].name", "Above 100")
                        .param("customSlabs[1].rate", "4.00"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasNoErrors("billForm"))
                .andExpect(content().string(containsString("Rs 440.00")));
    }

    @Test
    void pdfDownloadReturnsValidPdfBytes() throws Exception {
        mockMvc.perform(post("/bill/pdf")
                        .param("stateId", "legacy-sample")
                        .param("units", "250"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("electricity-bill.pdf")))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().string(containsString("%PDF-")));
    }

    @Test
    void allToolkitPagesRenderCleanly() throws Exception {
        mockMvc.perform(get("/appliances")).andExpect(status().isOk());
        mockMvc.perform(get("/reverse").param("targetBill", "1152.50").param("stateId", "legacy-sample"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("250")));
        mockMvc.perform(get("/savings").param("currentUnits", "350").param("targetBill", "1200"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/solar").param("rooftopKw", "3").param("stateId", "delhi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Net Metering")));
        mockMvc.perform(get("/compare").param("units", "250"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Maharashtra")));
        mockMvc.perform(get("/visualizer").param("stateId", "delhi"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FPPCA")));
    }

    @Test
    void pageCalculateShowsFriendlyErrorForNegativeUnits() throws Exception {
        mockMvc.perform(post("/calculate").param("units", "-5"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("billForm", "units"))
                .andExpect(content().string(containsString("Units must be at least 0.")))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void pageCalculateShowsFriendlyErrorForNonNumericInput() throws Exception {
        mockMvc.perform(post("/calculate").param("units", "abc"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("billForm", "units"))
                .andExpect(content().string(containsString("Please enter a whole number between 0 and 100000.")))
                .andExpect(content().string(not(containsString("Failed to convert"))));
    }

    @Test
    void apiCalculateReturnsBreakdownForLegacySample250Units() throws Exception {
        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\": \"legacy-sample\", \"units\": 250}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.units").value(250))
                .andExpect(jsonPath("$.lines", hasSize(3)))
                .andExpect(jsonPath("$.energyCharge").value(1050.00))
                .andExpect(jsonPath("$.fixedCharge").value(50.00))
                .andExpect(jsonPath("$.electricityDuty").value(52.50))
                .andExpect(jsonPath("$.totalBill").value(1152.50));
    }

    @Test
    void apiCalculateSupportsCommercialTou() throws Exception {
        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "state": "delhi",
                                  "category": "COMMERCIAL",
                                  "sanctionedLoadKw": 5.0,
                                  "billingPeriod": "MONTHLY",
                                  "touUnits": { "peakUnits": 100, "normalUnits": 200, "offPeakUnits": 100 }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.units").value(400))
                .andExpect(jsonPath("$.touAdjustment").isNumber())
                .andExpect(jsonPath("$.totalBill").isNumber());
    }

    @Test
    void apiStatesAndEstimatorsReturnExpectedJsonAnd400OnBadInput() throws Exception {
        mockMvc.perform(get("/api/states"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(5))));

        mockMvc.perform(post("/api/appliances/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "state": "delhi",
                                  "category": "DOMESTIC",
                                  "sanctionedLoadKw": 2.0,
                                  "appliances": [
                                    { "id": "ac", "name": "Split AC", "watts": 1500, "hoursPerDay": 5, "quantity": 1 }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMonthlyUnits").value(225))
                .andExpect(jsonPath("$.rankedAppliances", hasSize(1)));

        mockMvc.perform(post("/api/appliances/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appliances\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());

        mockMvc.perform(post("/api/solar/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\": \"maharashtra\", \"rooftopKw\": 3.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyUnitsGenerated").isNumber())
                .andExpect(jsonPath("$.paybackYears").isNumber());

        mockMvc.perform(post("/api/solar/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\": \"maharashtra\", \"rooftopKw\": 0.1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void apiCalculateReturns400ForBadInputs() throws Exception {
        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"units\": -1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value(containsString("0 and 100000")));

        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"units\": 100001}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"units\": 12.5}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void openApiAndActuatorHealthWork() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/calculate']").exists());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}

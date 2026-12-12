package com.example.billcalculator.service;

import com.example.billcalculator.model.Bill;
import com.example.billcalculator.model.BillLine;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

/**
 * Generates a clean, downloadable PDF summary of a calculated electricity bill using OpenPDF.
 */
@Service
public class BillPdfService {

    public byte[] renderPdf(Bill bill) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 40, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(22, 32, 50));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(85, 98, 117));
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(29, 78, 216));

            doc.add(new Paragraph("Electricity Bill Estimate", titleFont));
            doc.add(new Paragraph(
                    bill.stateName() + "  |  " + bill.category().displayName()
                            + "  |  " + bill.billingPeriod().displayName()
                            + "  |  Load: " + bill.sanctionedLoadKw() + " kW"
                            + "  |  Units: " + bill.units() + " kWh",
                    subFont));
            doc.add(new Paragraph(" "));

            if (!bill.lines().isEmpty()) {
                PdfPTable slabTable = new PdfPTable(new float[] {4f, 1.5f, 2f, 2f});
                slabTable.setWidthPercentage(100);
                addHeader(slabTable, headFont, "Slab", "Units", "Rate", "Amount");
                for (BillLine line : bill.lines()) {
                    addCell(slabTable, bodyFont, line.slabName(), Element.ALIGN_LEFT);
                    addCell(slabTable, bodyFont, String.valueOf(line.units()), Element.ALIGN_RIGHT);
                    addCell(slabTable, bodyFont, bill.currency() + " " + line.rate(), Element.ALIGN_RIGHT);
                    addCell(slabTable, bodyFont, bill.currency() + " " + line.amount(), Element.ALIGN_RIGHT);
                }
                doc.add(slabTable);
                doc.add(new Paragraph(" "));
            }

            PdfPTable summaryTable = new PdfPTable(new float[] {4f, 2f});
            summaryTable.setWidthPercentage(100);
            addHeader(summaryTable, headFont, "Charge Component", "Amount");
            addSummaryRow(summaryTable, bodyFont, "Base Energy Charge", bill.currency() + " " + bill.energyCharge());
            if (bill.touAdjustment().signum() != 0) {
                addSummaryRow(summaryTable, bodyFont, "Time-of-Day Adjustment", bill.currency() + " " + bill.touAdjustment());
            }
            if (bill.subsidyDiscount().signum() > 0) {
                addSummaryRow(summaryTable, bodyFont, "Subsidy Discount", "- " + bill.currency() + " " + bill.subsidyDiscount());
            }
            addSummaryRow(summaryTable, bodyFont, "Net Energy Charge", bill.currency() + " " + bill.netEnergyCharge());
            addSummaryRow(summaryTable, bodyFont, "Fixed / Demand Charge", bill.currency() + " " + bill.fixedCharge());
            if (bill.fppcaCharge().signum() != 0) {
                addSummaryRow(summaryTable, bodyFont, "FPPCA (" + bill.fppcaPaisePerUnit() + " p/unit)",
                        bill.currency() + " " + bill.fppcaCharge());
            }
            addSummaryRow(summaryTable, bodyFont, "Electricity Duty (" + bill.dutyPercent() + "%)",
                    bill.currency() + " " + bill.electricityDuty());
            if (bill.meterRent().signum() > 0) {
                addSummaryRow(summaryTable, bodyFont, "Meter Rent", bill.currency() + " " + bill.meterRent());
            }
            if (bill.otherCharges().signum() > 0) {
                addSummaryRow(summaryTable, bodyFont, "Other Charges", bill.currency() + " " + bill.otherCharges());
            }
            if (bill.roundingAdjustment().signum() != 0) {
                addSummaryRow(summaryTable, bodyFont, "Rounding Adjustment", bill.currency() + " " + bill.roundingAdjustment());
            }
            addSummaryRow(summaryTable, boldFont, "Total Bill (Effective " + bill.currency() + " " + bill.effectiveRatePerUnit() + "/unit)",
                    bill.currency() + " " + bill.totalBill());
            doc.add(summaryTable);

            doc.add(new Paragraph(" "));
            doc.add(new Paragraph(bill.explanation(), bodyFont));
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph(
                    bill.presetLabel() + " | Updated: " + bill.lastUpdated() + " | " + bill.sourceNote(),
                    subFont));

            doc.close();
            return out.toByteArray();
        } catch (DocumentException | java.io.IOException ex) {
            throw new IllegalStateException("Failed to generate PDF bill summary.", ex);
        }
    }

    private static void addHeader(PdfPTable table, Font font, String... headers) {
        for (int i = 0; i < headers.length; i++) {
            PdfPCell cell = new PdfPCell(new Phrase(headers[i], font));
            cell.setBackgroundColor(new Color(29, 78, 216));
            cell.setPadding(6);
            cell.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            table.addCell(cell);
        }
    }

    private static void addCell(PdfPTable table, Font font, String text, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(6);
        cell.setHorizontalAlignment(align);
        table.addCell(cell);
    }

    private static void addSummaryRow(PdfPTable table, Font font, String label, String value) {
        addCell(table, font, label, Element.ALIGN_LEFT);
        addCell(table, font, value, Element.ALIGN_RIGHT);
    }
}

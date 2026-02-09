package com.example.service;

import com.example.model.Order;
import com.example.model.OrderItem;
import com.example.repository.InvoiceRepository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final  InvoiceRepository invoiceRepository;

    public byte[] createInvoice(Long orderId) {

        // 1. Get order from orders table
      Order order = invoiceRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            // 2. Create PDF
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            // 3. Invoice header
            document.add(new Paragraph("INVOICE"));
            document.add(new Paragraph("----------------------------"));
            document.add(new Paragraph("Order Number : " + order.getOrderNumber()));
            document.add(new Paragraph("Order Date   : " + order.getCreatedAt()));
            document.add(new Paragraph("Status       : " + order.getOrderStatus()));
            document.add(new Paragraph(" "));

            // 4. Items from order
            document.add(new Paragraph("Items"));
            document.add(new Paragraph("----------------------------"));

            ObjectMapper mapper = new ObjectMapper();

            List<OrderItem> items =
                    mapper.readValue(
                        order.getItemsJson(),
                        new TypeReference<List<OrderItem>>() {}
                    );

            double totalPrice = 0;

            for (OrderItem item : items) {

                double itemTotal = item.getPrice() * item.getQuantity();
                totalPrice += itemTotal;

                document.add(new Paragraph(
                        item.getProductName()
                                + " x "
                                + item.getQuantity()
                                + " = ₹"
                                + itemTotal
                ));
            }

            // add total line after all items
            document.add(new Paragraph("----------------------------"));
            document.add(new Paragraph("Total Amount : ₹" + totalPrice));

            // 5. Total
            document.add(new Paragraph(" "));
            document.add(new Paragraph("----------------------------"));
//            document.add(new Paragraph("Total Amount : ₹" + order.getTotalAmount()));

            document.close();

            // 6. Return PDF bytes
            return out.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate invoice", e);
        }
    }
}

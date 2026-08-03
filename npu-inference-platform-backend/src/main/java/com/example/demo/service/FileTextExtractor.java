package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 文件文本提取服务。
 *
 * 作用：
 * 把 txt / md / pdf / docx 文件中的文本提取出来，
 * 后续交给 RAG 做切分、embedding 和检索。
 */
@Service
public class FileTextExtractor {

    /**
     * 从上传文件中提取纯文本。
     */
    public String extractText(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new BusinessException("文件不能为空");
        }

        String filename = file.getOriginalFilename();

        if (filename == null || filename.isBlank()) {
            throw new BusinessException("文件名不能为空");
        }

        String lowerFilename = filename.toLowerCase();

        try {
            if (lowerFilename.endsWith(".txt") || lowerFilename.endsWith(".md")) {
                return extractTextFile(file);
            }

            if (lowerFilename.endsWith(".pdf")) {
                return extractPdf(file);
            }

            if (lowerFilename.endsWith(".docx")) {
                return extractDocx(file);
            }

            throw new BusinessException("当前仅支持 txt / md / pdf / docx 文件");

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件解析失败：" + e.getMessage());
        }
    }

    /**
     * 解析 txt / md。
     */
    private String extractTextFile(MultipartFile file) throws Exception {
        return new String(file.getBytes(), StandardCharsets.UTF_8);
    }

    /**
     * 解析 PDF。
     *
     * 注意：
     * 这个方法适合“文字型 PDF”。
     * 如果 PDF 是扫描件图片，这里可能提取不出文字。
     */
    private String extractPdf(MultipartFile file) throws Exception {

        byte[] bytes = file.getBytes();

        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    /**
     * 解析 Word docx。
     *
     * 注意：
     * 这里只提取普通段落文本。
     * 表格、页眉页脚、图片文字等暂时不处理。
     */
    private String extractDocx(MultipartFile file) throws Exception {

        try (InputStream inputStream = file.getInputStream();
             XWPFDocument document = new XWPFDocument(inputStream)) {

            StringBuilder text = new StringBuilder();

            /**
             * 1. 提取普通段落。
             */
            document.getParagraphs().forEach(paragraph -> {
                String paragraphText = paragraph.getText();

                if (paragraphText != null && !paragraphText.isBlank()) {
                    text.append(paragraphText).append("\n");
                }
            });

            /**
             * 2. 提取表格文本。
             */
            document.getTables().forEach(table -> {
                table.getRows().forEach(row -> {
                    row.getTableCells().forEach(cell -> {
                        String cellText = cell.getText();

                        if (cellText != null && !cellText.isBlank()) {
                            text.append(cellText).append("\t");
                        }
                    });

                    text.append("\n");
                });
            });

            return text.toString();
        }
    }
}
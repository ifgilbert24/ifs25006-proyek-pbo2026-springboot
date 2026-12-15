package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.html.Div;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Penampil teks Markdown aman yang melakukan escape HTML mentah sebelum memformat judul, cetak tebal, daftar, dan tabel.
 */
public class MarkdownView extends Div {

    private static final Pattern BOLD_PATTERN = Pattern.compile("\\*\\*([^*]{1,500})\\*\\*");

    public MarkdownView(String markdown) {
        addClassName("pr-md");
        setMarkdown(markdown);
    }

    public void setMarkdown(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            getElement().setProperty("innerHTML", "");
            return;
        }
        StringBuilder html = new StringBuilder();
        String[] lines = markdown.split("\\r?\\n");
        boolean inList = false;
        boolean inTable = false;

        for (String rawLine : lines) {
            String escaped = escapeHtml(rawLine.trim());
            if (escaped.startsWith("|") && escaped.endsWith("|")) {
                if (inList) {
                    html.append("</ul>");
                    inList = false;
                }
                if (escaped.replace("|", "").replace("-", "").replace(":", "").trim().isEmpty()) {
                    continue;
                }
                if (!inTable) {
                    html.append("<table class='pr-table'><tbody>");
                    inTable = true;
                }
                html.append("<tr>");
                for (String cell : escaped.substring(1, escaped.length() - 1).split("\\|", -1)) {
                    html.append("<td>").append(formatInline(cell.trim())).append("</td>");
                }
                html.append("</tr>");
                continue;
            }
            if (inTable) {
                html.append("</tbody></table>");
                inTable = false;
            }
            if (escaped.startsWith("- ") || escaped.startsWith("* ")) {
                if (!inList) {
                    html.append("<ul style='margin:0.35rem 0;padding-left:1.25rem;'>");
                    inList = true;
                }
                html.append("<li>").append(formatInline(escaped.substring(2))).append("</li>");
                continue;
            }
            if (inList) {
                html.append("</ul>");
                inList = false;
            }
            if (escaped.startsWith("### ")) {
                html.append("<h4 style='margin:0.5rem 0 0.2rem 0;'>").append(formatInline(escaped.substring(4))).append("</h4>");
            } else if (escaped.startsWith("## ") || escaped.startsWith("# ")) {
                int cut = escaped.startsWith("## ") ? 3 : 2;
                html.append("<h3 style='margin:0.55rem 0 0.25rem 0;font-size:1rem;'>").append(formatInline(escaped.substring(cut))).append("</h3>");
            } else if (escaped.isEmpty()) {
                html.append("<div style='height:0.35rem;'></div>");
            } else {
                html.append("<p style='margin:0.25rem 0;'>").append(formatInline(escaped)).append("</p>");
            }
        }
        if (inList) {
            html.append("</ul>");
        }
        if (inTable) {
            html.append("</tbody></table>");
        }
        getElement().setProperty("innerHTML", html.toString());
    }

    private static String formatInline(String escaped) {
        Matcher m = BOLD_PATTERN.matcher(escaped);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, "<strong>" + Matcher.quoteReplacement(m.group(1)) + "</strong>");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

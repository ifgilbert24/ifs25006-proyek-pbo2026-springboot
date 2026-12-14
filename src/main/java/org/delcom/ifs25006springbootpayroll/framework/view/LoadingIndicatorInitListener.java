package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Mengatur bahasa dokumen HTML ke Indonesia, non-blocking stylesheet, boot shell awal, dan indikator pemuatan Vaadin.
 */
@Component
public class LoadingIndicatorInitListener implements VaadinServiceInitListener {

    private static final String BOOT_SHELL_HTML = """
            <div id="pr-boot" style="position:fixed;inset:0;z-index:90;display:flex;align-items:center;justify-content:center;background:#F8FAFC;font-family:system-ui,-apple-system,sans-serif;padding:1rem;">
              <div style="max-width:420px;width:100%;background:#FFFFFF;border:1px solid #E2E8F0;border-radius:12px;padding:2rem 1.75rem;box-shadow:0 4px 16px rgba(15,23,42,0.06);">
                <p style="margin:0;font-size:1.5rem;font-weight:700;color:#0F172A;">Sistem Penggajian</p>
                <p style="margin:0.5rem 0 0 0;font-size:0.875rem;color:#475569;">Memuat antarmuka penggajian...</p>
              </div>
            </div>
            <script>
              (() => {
                const outlet = document.getElementById('outlet');
                const boot = document.getElementById('pr-boot');
                if (!outlet || !boot) return;
                const obs = new MutationObserver(() => {
                  if (outlet.children.length > 1) {
                    boot.remove();
                    obs.disconnect();
                  }
                });
                obs.observe(outlet, { childList: true });
              })();
            </script>
            """;

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addIndexHtmlRequestListener(response -> {
            Document doc = response.getDocument();
            Element html = doc.selectFirst("html");
            if (html != null) {
                html.attr("lang", "id");
            }
            for (Element link : doc.head().select("link[rel=stylesheet]")) {
                String href = link.attr("href");
                if (href.contains("lumo.css") || href.contains("styles.css")) {
                    link.attr("rel", "preload");
                    link.attr("as", "style");
                    link.attr("onload", "this.onload=null;this.rel='stylesheet'");
                    doc.head().append("<noscript><link rel=\"stylesheet\" href=\"" + href + "\"></noscript>");
                }
            }
            Element outlet = doc.body().selectFirst("#outlet");
            if (outlet != null && outlet.selectFirst("#pr-boot") == null) {
                outlet.append(BOOT_SHELL_HTML);
            }
        });
        event.getSource().addUIInitListener(uiEvent -> {
            var config = uiEvent.getUI().getLoadingIndicatorConfiguration();
            config.setApplyDefaultTheme(true);
            config.setFirstDelay(200);
            config.setSecondDelay(1000);
            config.setThirdDelay(3000);
        });
    }
}

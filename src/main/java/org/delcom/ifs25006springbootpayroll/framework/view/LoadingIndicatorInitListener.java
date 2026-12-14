package org.delcom.ifs25006springbootpayroll.framework.view;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Mengatur bahasa dokumen HTML ke Indonesia dan indikator pemuatan global Vaadin.
 */
@Component
public class LoadingIndicatorInitListener implements VaadinServiceInitListener {

    @Override
    public void serviceInit(ServiceInitEvent event) {
        event.addIndexHtmlRequestListener(response -> {
            Element html = response.getDocument().selectFirst("html");
            if (html != null) {
                html.attr("lang", "id");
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

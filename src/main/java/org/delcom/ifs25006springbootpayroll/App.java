package org.delcom.ifs25006springbootpayroll;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Inline;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.server.PWA;
import com.vaadin.flow.theme.lumo.Lumo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Titik masuk aplikasi Spring Boot dan Vaadin untuk Sistem Penggajian Karyawan.
 */
@SpringBootApplication
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet("styles.css")
@PWA(name = "Sistem Penggajian", shortName = "Payroll", iconPath = "icons/icon.png")
public class App implements AppShellConfigurator {

    private static final String LANDMARK_SCRIPT =
            "(function(){function t(){var e=document.querySelector('vaadin-connection-indicator');"
                    + "if(e){e.setAttribute('role','region');e.setAttribute('aria-label','Status koneksi');return true;}return false;}"
                    + "function w(){if(!t()){var o=new MutationObserver(function(){if(t())o.disconnect();});"
                    + "o.observe(document.body,{childList:true});}}"
                    + "if(document.body)w();else document.addEventListener('DOMContentLoaded',w,{once:true});})();";

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.setPageTitle("Sistem Penggajian | Payroll");
        settings.addMetaTag(
                "description",
                "Aplikasi web Sistem Penggajian Karyawan untuk mengelola data karyawan, absensi, PPh 21 TER, BPJS, persetujuan payroll, dan slip gaji."
        );
        settings.addInlineWithContents(Inline.Position.APPEND, LANDMARK_SCRIPT, Inline.Wrapping.JAVASCRIPT);
    }

    public static void main(String[] args) {
        DotEnv.load();
        SpringApplication.run(App.class, args);
    }
}

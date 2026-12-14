package org.delcom.ifs25006springbootpayroll;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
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

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.setPageTitle("Sistem Penggajian | Payroll");
        settings.addMetaTag(
                "description",
                "Aplikasi web Sistem Penggajian Karyawan untuk mengelola data karyawan, absensi, PPh 21 TER, BPJS, persetujuan payroll, dan slip gaji."
        );
    }

    public static void main(String[] args) {
        DotEnv.load();
        SpringApplication.run(App.class, args);
    }
}

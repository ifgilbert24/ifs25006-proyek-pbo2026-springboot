package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.shared.communication.PushMode;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.DomainException;
import org.delcom.ifs25006springbootpayroll.usecase.AiAdminUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.AiSupport;
import org.delcom.ifs25006springbootpayroll.usecase.CopilotUseCase;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Panel samping kanan Copilot Payroll dengan konteks halaman otomatis, streaming token, chip sumber data, dan umpan balik.
 */
public class AiPanel extends Div {

    private final CopilotUseCase copilotUseCase;
    private final AiAdminUseCase aiAdminUseCase;
    private final AiSupport aiSupport;

    private final Div disabledBanner = new Div();
    private final Span contextChip = new Span("Konteks: Beranda");
    private final Div suggestionsBar = new Div();
    private final Div messagesWrap = new Div();
    private final TextField promptField = new TextField();
    private final Button sendBtn = new Button("Kirim", VaadinIcon.PAPERPLANE.create());
    private final Button stopBtn = new Button("Hentikan", VaadinIcon.STOP.create());

    private User activeUser;
    private String currentRoute = "";
    private Integer contextRunId;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public AiPanel(CopilotUseCase copilotUseCase, AiAdminUseCase aiAdminUseCase, AiSupport aiSupport) {
        this.copilotUseCase = copilotUseCase;
        this.aiAdminUseCase = aiAdminUseCase;
        this.aiSupport = aiSupport;

        addClassName("pr-copilot-drawer");
        setId("ai-copilot-drawer");
        getElement().setAttribute("role", "complementary");
        getElement().setAttribute("aria-label", "Asisten Copilot Payroll");
        setVisible(false);

        Span badge = new Span("Dibantu AI");
        badge.addClassName("pr-ai-badge");
        H2 title = new H2("Copilot Payroll");
        title.getStyle().set("font-size", "1.05rem");
        Button closeBtn = new Button(VaadinIcon.CLOSE.create(), e -> setVisible(false));
        closeBtn.setAriaLabel("Tutup panel Copilot");
        closeBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        HorizontalLayout header = new HorizontalLayout(title, badge, closeBtn);
        header.setWidthFull();
        header.setAlignItems(FlexComponent.Alignment.CENTER);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.getStyle().set("padding", "0.85rem 1rem").set("border-bottom", "1px solid var(--pr-border)");

        disabledBanner.addClassName("pr-banner");
        disabledBanner.addClassName("pr-banner-warn");
        disabledBanner.setText("Fitur AI belum aktif, hubungi Admin.");
        disabledBanner.getStyle().set("margin", "0.75rem 1rem 0 1rem");

        contextChip.addClassName("pr-chip");
        contextChip.getStyle().set("margin", "0.65rem 1rem 0 1rem").set("width", "fit-content");
        suggestionsBar.addClassName("pr-filter-chips");
        suggestionsBar.getStyle().set("padding", "0.5rem 1rem 0 1rem");

        messagesWrap.addClassName("pr-copilot-messages");
        messagesWrap.getElement().setAttribute("aria-live", "polite");

        promptField.setId("ai-copilot-input");
        promptField.setPlaceholder("Tanya tentang run, pajak, atau slip...");
        promptField.setWidthFull();
        promptField.setAriaLabel("Pertanyaan ke Copilot Payroll");
        sendBtn.setId("ai-copilot-send");
        sendBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        sendBtn.addClickShortcut(Key.ENTER);
        sendBtn.addClickListener(e -> submitQuestion(promptField.getValue()));

        stopBtn.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_SMALL);
        stopBtn.setVisible(false);
        stopBtn.addClickListener(e -> cancelled.set(true));

        HorizontalLayout inputBar = new HorizontalLayout(promptField, sendBtn, stopBtn);
        inputBar.setWidthFull();
        inputBar.setAlignItems(FlexComponent.Alignment.CENTER);
        inputBar.setSpacing(true);

        Paragraph disclaimer = new Paragraph("Saran AI. Periksa sebelum mengambil keputusan.");
        disclaimer.addClassName("pr-small");
        disclaimer.getStyle().set("margin", "0.35rem 0 0 0").set("font-size", "0.75rem");

        Div footer = new Div(inputBar, disclaimer);
        footer.getStyle().set("padding", "0.75rem 1rem").set("border-top", "1px solid var(--pr-border)");

        add(header, disabledBanner, contextChip, suggestionsBar, messagesWrap, footer);
    }

    public void toggle() {
        setVisible(!isVisible());
    }

    public void setContext(User user, String route, Integer runId) {
        this.activeUser = user;
        this.currentRoute = route == null ? "" : route;
        this.contextRunId = runId;

        boolean available = aiSupport.isAvailable();
        disabledBanner.setVisible(!available);
        promptField.setEnabled(available);
        sendBtn.setEnabled(available);

        contextChip.setText("Konteks: " + (currentRoute.isBlank() ? "Beranda" : currentRoute)
                + (runId != null ? " (Run #" + runId + ")" : ""));

        suggestionsBar.removeAll();
        if (user != null && available) {
            for (String s : copilotUseCase.suggestionsFor(user, currentRoute)) {
                Button chip = new Button(s, e -> submitQuestion(s));
                chip.addClassName("pr-chip");
                chip.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                suggestionsBar.add(chip);
            }
        }
    }

    private void submitQuestion(String rawQuestion) {
        if (activeUser == null || rawQuestion == null || rawQuestion.isBlank() || !aiSupport.isAvailable()) {
            return;
        }
        String question = rawQuestion.trim();
        promptField.clear();

        Div userBubble = new Div(new Span(question));
        userBubble.addClassName("pr-msg-user");
        messagesWrap.add(userBubble);

        Div aiBubble = new Div();
        aiBubble.addClassName("pr-msg-ai");
        SkeletonBlock skeleton = new SkeletonBlock(2);
        MarkdownView mdView = new MarkdownView("");
        mdView.setVisible(false);
        aiBubble.add(skeleton, mdView);
        messagesWrap.add(aiBubble);

        cancelled.set(false);
        UI ui = UI.getCurrent();
        if (ui == null || isMockEnvironment()) {
            executeSync(question, skeleton, mdView, aiBubble);
            return;
        }

        ui.getPushConfiguration().setPushMode(PushMode.AUTOMATIC);
        sendBtn.setVisible(false);
        stopBtn.setVisible(true);
        StringBuilder streamBuf = new StringBuilder();

        CompletableFuture.runAsync(() -> {
            try {
                CopilotUseCase.CopilotReply reply = copilotUseCase.ask(activeUser, question, contextRunId, chunk -> {
                    if (!cancelled.get()) {
                        streamBuf.append(chunk);
                        ui.access(() -> {
                            skeleton.setVisible(false);
                            mdView.setVisible(true);
                            mdView.setMarkdown(streamBuf.toString());
                        });
                    }
                });
                ui.access(() -> {
                    skeleton.setVisible(false);
                    mdView.setVisible(true);
                    mdView.setMarkdown(reply.answer());
                    appendMeta(aiBubble, reply);
                    stopBtn.setVisible(false);
                    sendBtn.setVisible(true);
                });
            } catch (DomainException ex) {
                ui.access(() -> {
                    skeleton.setVisible(false);
                    mdView.setVisible(true);
                    mdView.setMarkdown(ex.getMessage());
                    stopBtn.setVisible(false);
                    sendBtn.setVisible(true);
                });
            }
        });
    }

    private void executeSync(String question, SkeletonBlock skeleton, MarkdownView mdView, Div aiBubble) {
        try {
            CopilotUseCase.CopilotReply reply = copilotUseCase.ask(activeUser, question, contextRunId, chunk -> {});
            skeleton.setVisible(false);
            mdView.setVisible(true);
            mdView.setMarkdown(reply.answer());
            appendMeta(aiBubble, reply);
        } catch (DomainException ex) {
            skeleton.setVisible(false);
            mdView.setVisible(true);
            mdView.setMarkdown(ex.getMessage());
        }
    }

    private void appendMeta(Div bubble, CopilotUseCase.CopilotReply reply) {
        Span sourceChip = new Span("Dasar data: " + reply.groundingSource());
        sourceChip.addClassName("pr-chip");
        Span verifyBadge = reply.numbersVerified()
                ? StatusBadge.info("Angka terverifikasi")
                : StatusBadge.danger("Perlu dicek (" + String.join(", ", reply.unverifiedNumbers()) + ")");

        Button upBtn = new Button(VaadinIcon.THUMBS_UP_O.create());
        upBtn.setAriaLabel("Jawaban membantu");
        upBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        Button downBtn = new Button(VaadinIcon.THUMBS_DOWN_O.create());
        downBtn.setAriaLabel("Jawaban kurang tepat");
        downBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);

        upBtn.addClickListener(e -> {
            aiAdminUseCase.submitFeedback(activeUser, reply.featureCode(), true, null);
            upBtn.setEnabled(false);
            downBtn.setEnabled(false);
            UiHelpers.notifySuccess("Terima kasih atas penilaian Anda.");
        });
        downBtn.addClickListener(e -> {
            aiAdminUseCase.submitFeedback(activeUser, reply.featureCode(), false, "Kurang akurat");
            upBtn.setEnabled(false);
            downBtn.setEnabled(false);
            UiHelpers.notifySuccess("Umpan balik tersimpan untuk evaluasi.");
        });

        HorizontalLayout metaRow = new HorizontalLayout(sourceChip, verifyBadge, upBtn, downBtn);
        metaRow.setAlignItems(FlexComponent.Alignment.CENTER);
        metaRow.getStyle().set("flex-wrap", "wrap").set("margin-top", "0.5rem");
        bubble.add(metaRow);
    }

    private static boolean isMockEnvironment() {
        VaadinService service = VaadinService.getCurrent();
        for (Class<?> cls = service == null ? null : service.getClass(); cls != null; cls = cls.getSuperclass()) {
            if (cls.getName().contains("Mock")) {
                return true;
            }
        }
        return service == null;
    }
}

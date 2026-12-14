package org.delcom.ifs25006springbootpayroll.framework.view.component;

import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Medan input nominal Rupiah bilangan bulat dengan awalan Rp, pemisah ribuan titik, dan inputmode numerik.
 */
public class MoneyField extends CustomField<Long> {

    private static final DecimalFormatSymbols ID_SYMBOLS = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("id-ID"));
    private final TextField inner = new TextField();
    private Long internalValue;

    public MoneyField(String label) {
        setLabel(label);
        Span prefix = new Span("Rp");
        prefix.addClassName("pr-small");
        inner.setPrefixComponent(prefix);
        inner.setWidthFull();
        inner.addClassName("pr-money");
        inner.getElement().setAttribute("inputmode", "numeric");
        inner.addValueChangeListener(e -> {
            if (!e.isFromClient()) {
                return;
            }
            Long parsed = parseDigits(e.getValue());
            internalValue = parsed;
            if (parsed != null) {
                String formatted = formatDigits(parsed);
                if (!formatted.equals(e.getValue())) {
                    inner.setValue(formatted);
                }
            }
            setModelValue(parsed, true);
        });
        add(inner);
        setWidthFull();
    }

    public void setInnerId(String id) {
        UiHelpers.setInnerInputId(inner, id);
    }

    public void setReadOnlyMode(boolean readOnly) {
        setReadOnly(readOnly);
        inner.setReadOnly(readOnly);
    }

    @Override
    protected Long generateModelValue() {
        return parseDigits(inner.getValue());
    }

    @Override
    protected void setPresentationValue(Long newPresentationValue) {
        internalValue = newPresentationValue;
        inner.setValue(newPresentationValue == null ? "" : formatDigits(newPresentationValue));
    }

    @Override
    public Long getValue() {
        return internalValue;
    }

    private static Long parseDigits(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String formatDigits(long value) {
        return new DecimalFormat("#,##0", ID_SYMBOLS).format(value);
    }
}

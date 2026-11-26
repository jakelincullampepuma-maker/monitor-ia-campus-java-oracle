package pe.monitorcampus.web.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HtmlContainer;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.util.function.Consumer;

/** Flow components with the semantic HTML and CSS slots of Rose's design. */
public final class Elements {
    private Elements() {}
    public static HtmlContainer node(String tag, String css, Component... children) {
        var result = new HtmlContainer(tag, children);
        result.setClassName(css);
        return result;
    }
    public static HtmlContainer text(String tag, String css, String value) {
        var result = node(tag, css); result.setText(value); return result;
    }
    public static NativeButton button(String label, String css, Runnable action) {
        var result = new NativeButton(label, event -> action.run());
        result.setClassName(css); result.getElement().setAttribute("type", "button"); return result;
    }
    public static NativeButton iconButton(String icon, String label, String css, Runnable action) {
        var result = button("", css, action); result.add(icon(icon));
        result.setAriaLabel(label); result.getElement().setAttribute("title", label); return result;
    }
    public static Image icon(String name) {
        var result = new Image("assets/icons/" + name + ".svg", "");
        result.setClassName("rose-icon"); result.getElement().setAttribute("aria-hidden", "true");
        return result;
    }
    public static Image photo(String name, String alternative) {
        return new Image("assets/photos/" + name + ".jpg", alternative);
    }
    public static Input input(String label, String placeholder, Consumer<String> change) {
        var result = new Input(ValueChangeMode.EAGER);
        result.setAriaLabel(label); result.setPlaceholder(placeholder);
        result.getElement().setAttribute("maxlength", "120");
        result.addValueChangeListener(event -> change.accept(event.getValue())); return result;
    }
    public static HtmlContainer choice(String label, Consumer<String> change, String... options) {
        var result = node("select", ""); result.getElement().setAttribute("aria-label", label);
        for (var value : options) {
            var option = text("option", "", value);
            option.getElement().setAttribute("value", value); result.add(option);
        }
        result.getElement().addEventListener("change", event ->
                change.accept(event.getEventData().get("element.value").asText()))
                .addEventData("element.value"); return result;
    }
    public static HtmlContainer heading(String eyebrow, String title, String description) {
        return node("div", "page-intro", node("div", "", text("span", "eyebrow", eyebrow),
                text("h1", "", title), text("p", "", description)));
    }
    public static HtmlContainer empty(String title, String description) {
        return node("section", "panel rose-empty", icon("courses"), text("h2", "", title), text("p", "", description));
    }
    public static HtmlContainer notice(String message) {
        return text("div", "wb-notice", message);
    }
}

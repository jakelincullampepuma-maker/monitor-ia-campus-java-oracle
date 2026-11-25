package pe.monitorcampus.web;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.server.AppShellSettings;

@StyleSheet("styles/fonts.css")
@StyleSheet("styles/semantic-base.css")
@StyleSheet("styles/rose-index.css")
@StyleSheet("styles/rose-identity.css")
@StyleSheet("styles/rose-modules.css")
@StyleSheet("styles/flow-adaptation.css")
public class CampusShell implements AppShellConfigurator {
    @Override public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon","assets/icons/courses.svg","20x20");
    }
}

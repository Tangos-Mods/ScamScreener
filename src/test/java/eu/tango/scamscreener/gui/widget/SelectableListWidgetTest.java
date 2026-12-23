package eu.tango.scamscreener.gui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SelectableListWidgetTest {
    // Two full rows and a strip of 10 pixels below them.
    private final SelectableListWidget<String> widget = new SelectableListWidget<>(0, 0, 100, 50, 20, null);

    SelectableListWidgetTest() {
        widget.setRows(List.of("a", "b", "c", "d", "e"));
    }

    @Test
    void clickBelowTheLastDrawnRowSelectsNothing() {
        assertFalse(widget.mouseClicked(10, 45, InputConstants.MOUSE_BUTTON_LEFT));

        assertEquals(-1, widget.selectedIndex());
    }

    @Test
    void scrollingSidewaysDoesNotMoveTheList() {
        widget.mouseScrolled(10, 10, 0);

        widget.mouseClicked(10, 10, InputConstants.MOUSE_BUTTON_LEFT);
        assertEquals(0, widget.selectedIndex());
    }

    @Test
    void restoredSelectionKeepsTheScrollPosition() {
        widget.mouseClicked(10, 10, InputConstants.MOUSE_BUTTON_LEFT);
        widget.mouseScrolled(10, 10, -1);
        widget.mouseScrolled(10, 10, -1);

        widget.restoreSelection(0);

        assertEquals(0, widget.selectedIndex());
        widget.mouseClicked(10, 10, InputConstants.MOUSE_BUTTON_LEFT);
        assertEquals(2, widget.selectedIndex());
    }
}

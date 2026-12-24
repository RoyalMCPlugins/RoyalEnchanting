package com.mystipixel.royalenchanting.gui;

import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import static com.mystipixel.royalenchanting.gui.MenuListener.Decision;
import static com.mystipixel.royalenchanting.gui.MenuListener.Where;
import static com.mystipixel.royalenchanting.gui.MenuListener.decide;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MenuListenerTest {

    @Test
    void shiftClickInOwnInventoryMovesTheItemIn() {
        assertEquals(Decision.INSERT, decide(Where.OWN_INVENTORY, ClickType.SHIFT_LEFT, false));
        assertEquals(Decision.INSERT, decide(Where.OWN_INVENTORY, ClickType.SHIFT_RIGHT, false));
    }

    // RoyalJoin cancels clicks on its pinned items at LOW; the table must not take them in
    @Test
    void shiftClickRefusedElsewhereMovesNothing() {
        assertEquals(Decision.REFUSE_INSERT, decide(Where.OWN_INVENTORY, ClickType.SHIFT_LEFT, true));
        assertEquals(Decision.REFUSE_INSERT, decide(Where.OWN_INVENTORY, ClickType.SHIFT_RIGHT, true));
    }

    @Test
    void menuButtonsStillWorkWhenRefusedElsewhere() {
        assertEquals(Decision.TOP_CLICK, decide(Where.MENU, ClickType.LEFT, true));
        assertEquals(Decision.TOP_SHIFT_CLICK, decide(Where.MENU, ClickType.SHIFT_LEFT, true));
    }

    @Test
    void onlyPlainAndShiftClicksActInTheMenu() {
        assertEquals(Decision.TOP_CLICK, decide(Where.MENU, ClickType.RIGHT, false));
        for (ClickType other : new ClickType[]{ClickType.DOUBLE_CLICK, ClickType.NUMBER_KEY, ClickType.MIDDLE,
                ClickType.DROP, ClickType.CONTROL_DROP, ClickType.SWAP_OFFHAND}) {
            assertEquals(Decision.CANCEL, decide(Where.MENU, other, false), other.name());
        }
    }

    @Test
    void ownInventoryClicksThatCouldCrossTheBoundaryAreBlocked() {
        assertEquals(Decision.CANCEL, decide(Where.OWN_INVENTORY, ClickType.DOUBLE_CLICK, false));
        assertEquals(Decision.CANCEL, decide(Where.OWN_INVENTORY, ClickType.NUMBER_KEY, false));
        assertEquals(Decision.CANCEL, decide(Where.OWN_INVENTORY, ClickType.SWAP_OFFHAND, false));
        assertEquals(Decision.ALLOW, decide(Where.OWN_INVENTORY, ClickType.LEFT, false));
        // left as it is: an already cancelled click stays cancelled
        assertEquals(Decision.ALLOW, decide(Where.OWN_INVENTORY, ClickType.LEFT, true));
    }

    @Test
    void clicksOutsideTheWindowAreCancelled() {
        assertEquals(Decision.CANCEL, decide(Where.OUTSIDE, ClickType.LEFT, false));
        assertEquals(Decision.CANCEL, decide(Where.OUTSIDE, ClickType.SHIFT_LEFT, false));
    }
}

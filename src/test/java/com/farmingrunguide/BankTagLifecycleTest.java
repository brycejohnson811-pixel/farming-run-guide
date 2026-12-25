package com.farmingrunguide;

import org.junit.Test;
import static org.junit.Assert.*;

public class BankTagLifecycleTest
{
    private static final String OWN="farming-run-guide:needed";

    @Test public void closesOnlyOwnActiveOrRememberedTag()
    {
        assertTrue(FarmBankController.shouldCloseRememberedTag(OWN,OWN));
        assertTrue(FarmBankController.shouldCloseRememberedTag(OWN,null));
        assertTrue(FarmBankController.shouldCloseRememberedTag(null,OWN));
        assertFalse(FarmBankController.shouldCloseRememberedTag(null,null));
    }

    @Test public void neverClosesAnUnrelatedActiveOrRememberedTag()
    {
        assertFalse(FarmBankController.shouldCloseRememberedTag("slayer","slayer"));
        assertFalse(FarmBankController.shouldCloseRememberedTag("slayer",OWN));
        assertFalse(FarmBankController.shouldCloseRememberedTag(null,"slayer"));
        assertFalse(FarmBankController.shouldCloseRememberedTag("farming-run-guide",null));
    }
}

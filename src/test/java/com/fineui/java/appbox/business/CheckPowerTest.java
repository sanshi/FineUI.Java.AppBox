package com.fineui.java.appbox.business;

import com.fineui.java.core.EventArgs;
import com.fineui.java.core.PageContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CheckPowerTest {
    @CheckPower("View")
    static class TestPage extends PageBase {
        @CheckPower("Edit")
        public void Save(Object sender, EventArgs e) { }

        @CheckPower(" ")
        public void Invalid(Object sender, EventArgs e) { }
    }

    @AfterEach
    void clear() {
        PageContext.clear();
    }

    @Test
    void pageAndOperationUseSeparateRules() throws Exception {
        AuthService auth = mock(AuthService.class);
        var authorizer = new CheckPowerAuthorizer(auth);
        var request = new MockHttpServletRequest();
        var pageRule = TestPage.class.getAnnotation(CheckPower.class);
        var operation = TestPage.class.getMethod("Save", Object.class, EventArgs.class).getAnnotation(CheckPower.class);
        var invalid = TestPage.class.getMethod("Invalid", Object.class, EventArgs.class).getAnnotation(CheckPower.class);

        assertEquals("View", pageRule.value());
        assertEquals("Edit", operation.value());
        assertThrows(IllegalStateException.class, () -> authorizer.authorize(invalid, request));
        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.checkPower("Edit")).thenReturn(true, false);
        assertTrue(authorizer.authorize(operation, request).get());
        assertFalse(authorizer.authorize(operation, request).get());
    }

    @Test
    void explicitCheckAbortsOnlyDeniedOperations() {
        TestPage page = new TestPage();
        page.authService = mock(AuthService.class);
        when(page.authService.isAuthenticated()).thenReturn(true);
        when(page.authService.checkPower("Edit")).thenReturn(true, false);
        PageContext.begin(page, true, "test");
        PageContext.current().beginPostbackBusiness();

        assertThrows(IllegalArgumentException.class, () -> page.checkPowerOrAbort(null));
        assertThrows(IllegalArgumentException.class, () -> page.checkPowerOrAbort(" "));
        assertTrue(page.checkPowerOrAbort("Edit"));
        assertNull(PageContext.current().abortCommand());
        assertFalse(page.checkPowerOrAbort("Edit"));
        assertNotNull(PageContext.current().abortCommand());
    }
}

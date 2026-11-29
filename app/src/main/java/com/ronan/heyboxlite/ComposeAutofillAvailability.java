package com.ronan.heyboxlite;

import android.content.Context;
import android.os.Build;
import android.view.autofill.AutofillManager;

/** Called by the Compose 1.7.6 build-time guard before constructing AndroidAutofill. */
public final class ComposeAutofillAvailability {
    private ComposeAutofillAvailability() {}

    public static boolean hasService(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && context.getSystemService(AutofillManager.class) != null;
    }
}

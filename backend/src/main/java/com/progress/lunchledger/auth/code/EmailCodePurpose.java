package com.progress.lunchledger.auth.code;

public enum EmailCodePurpose {
    /** Confirms the email of a sign-up; the account is created once the code is entered. */
    REGISTER,
    /** Lets the owner of an account set a new password. */
    PASSWORD_RESET
}

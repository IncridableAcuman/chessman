export const MIN_PASSWORD_LENGTH = 8;
const USERNAME_REGEX = /^[A-Za-z0-9_]{3,24}$/;
const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

export function validatePasswordStrength(password) {
  const rawPassword = typeof password === "string" ? password : "";
  if (
    rawPassword.length < MIN_PASSWORD_LENGTH ||
    !/\p{L}/u.test(rawPassword) ||
    !/\p{Nd}/u.test(rawPassword)
  ) {
    return {
      ok: false,
      code: "INVALID_PASSWORD",
      message: "Password must be at least 8 characters and include at least one letter and one digit.",
    };
  }
  return { ok: true, password: rawPassword };
}

export function validateRegistrationInput({ username, email, password }) {
  const cleanUsername = typeof username === "string" ? username.trim() : "";
  const cleanEmail = typeof email === "string" ? email.trim() : "";

  if (!USERNAME_REGEX.test(cleanUsername)) {
    return {
      ok: false,
      code: "INVALID_USERNAME",
      message: "Username must be 3-24 letters, digits, or underscores.",
    };
  }
  if (!EMAIL_REGEX.test(cleanEmail)) {
    return {
      ok: false,
      code: "INVALID_EMAIL",
      message: "Enter a valid email address.",
    };
  }

  const passwordCheck = validatePasswordStrength(password);
  if (!passwordCheck.ok) {
    return passwordCheck;
  }

  return {
    ok: true,
    username: cleanUsername,
    email: cleanEmail,
    password: passwordCheck.password,
  };
}

export function validateChangePasswordInput({ currentPassword, newPassword }) {
  const rawCurrent = typeof currentPassword === "string" ? currentPassword : "";
  if (rawCurrent.length < MIN_PASSWORD_LENGTH) {
    return {
      ok: false,
      code: "INVALID_CREDENTIALS",
      message: "Current password is invalid.",
    };
  }
  const newCheck = validatePasswordStrength(newPassword);
  if (!newCheck.ok) {
    return newCheck;
  }
  return {
    ok: true,
    currentPassword: rawCurrent,
    newPassword: newCheck.password,
  };
}

export function validateLoginInput({ identifier, password }) {
  const cleanIdentifier = typeof identifier === "string" ? identifier.trim() : "";
  const rawPassword = typeof password === "string" ? password : "";

  if (!cleanIdentifier) {
    return {
      ok: false,
      code: "INVALID_IDENTIFIER",
      message: "Enter your email or username.",
    };
  }
  if (rawPassword.length < MIN_PASSWORD_LENGTH) {
    return {
      ok: false,
      code: "INVALID_PASSWORD",
      message: "Password must be at least 8 characters.",
    };
  }

  return {
    ok: true,
    identifier: cleanIdentifier,
    password: rawPassword,
  };
}

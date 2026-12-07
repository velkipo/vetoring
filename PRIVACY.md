# Privacy Policy — VetoRing

**Effective date:** December 3, 2026  
**Application:** VetoRing (`dev.velkipo.vetoring`)  
**Developer:** velkipo  
**Contact:** [hello@velkipo.dev](mailto:hello@velkipo.dev)

---

## 1. Summary

**VetoRing is 100% offline and private by design.**  
We do not collect, transmit, sell, share, or store any personal data on external servers. Everything VetoRing processes stays strictly on your device.

---

## 2. Zero Data Collection & No Network Access

- **No internet permission:** VetoRing does **not** request the `android.permission.INTERNET` permission. The application cannot connect to the internet or transmit data off your device.
- **No cloud backups:** `android:allowBackup` is explicitly set to `false` so Android does not back up your local rules, lists, or call screening history to cloud backup services.
- **No accounts, analytics, or ads:** VetoRing contains no user accounts, no third-party analytics, no crash-reporting SDKs, and no advertising SDKs.

---

## 3. Permissions & How They Are Used Locally

VetoRing follows strict data minimization and requests optional permissions only when you enable the corresponding feature:

| Permission / System Role | Required? | Purpose (100% Local on Device) |
| :--- | :--- | :--- |
| **Call Screening Role (`ROLE_CALL_SCREENING`)** | Required to filter calls | Allows Android to ask VetoRing whether an incoming call should be allowed, silenced, or rejected according to your local rules. |
| **`READ_PHONE_STATE` & `READ_PHONE_NUMBERS`** | Optional | Used only when per-SIM / eSIM filtering is enabled, to identify active SIM/eSIM slots and determine which line is receiving an incoming call. |
| **`READ_CONTACTS`** | Optional | Used only if you enable the *"Except my Contacts"* rule or choose to import numbers from your address book into your allow/block lists. |
| **`POST_NOTIFICATIONS`** | Optional | Used only if you enable notifications for blocked or silenced calls. |

- **No system call log access:** VetoRing does **not** request `READ_CALL_LOG`.

---

## 4. Data Stored on Your Device

All data created or used by VetoRing is stored exclusively in the app's private local storage on your device:

- **Filtering rules, schedules, and allow/block lists:** Your per-SIM or global preferences and manually added or imported phone number patterns.
- **Local screening history:** Calls evaluated by `CallScreeningService` (number or hidden status, matched contact display name when applicable, SIM slot, decision, reason, and timestamp) stored locally so you can review or manage filtered calls. Old records are automatically purged according to the local retention window (90 days by default).
- **Optional Debug Mode logs:** Disabled by default. When explicitly enabled by you in **Settings**, VetoRing writes local diagnostic logs (device OS version, app configuration snapshot, and screening decisions) solely on your device, and automatically deletes them when Debug Mode is turned off. Diagnostic `.txt` files never leave your device unless you explicitly choose **Save** or **Share** using Android's system file picker or share sheet.

---

## 5. Your Rights & Data Deletion

Because all data remains solely on your device and we have no access to it, you have full control at all times:

- Delete individual list entries or clear history inside the app.
- Use **Factory reset** in **Settings** to wipe all local rules, lists, and history.
- Uninstall VetoRing to permanently remove all local app data from your device.

---

## 6. Changes to This Policy

If future versions introduce new features or permissions, this Privacy Policy will be updated alongside the corresponding release and reflected in the repository and official website.

---

## 7. Contact

If you have any questions regarding privacy in VetoRing, visit [https://vetoring.app/](https://vetoring.app/) or contact:  
**velkipo** — [hello@velkipo.dev](mailto:hello@velkipo.dev)

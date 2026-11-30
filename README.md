<div align="center">

# 💸 Explit

**Split expenses with your people. Settle up without the awkwardness.**

An Android expense-sharing app for classmates, housemates, trips, events, and organizations, built with Jetpack Compose and Firebase.

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-6750A4?style=for-the-badge&logo=materialdesign&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)
![Min SDK](https://img.shields.io/badge/Min%20SDK-26-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Target SDK](https://img.shields.io/badge/Target%20SDK-37-3DDC84?style=for-the-badge&logo=android&logoColor=white)

[Features](#-features) •
[Getting Started](#-getting-started) •
[How It Works](#-how-the-money-math-works) •
[Architecture](#-architecture) •
[Testing](#-testing) •
[Troubleshooting](#-troubleshooting)

</div>

---

## 📖 Overview

Explit lets groups track shared costs and settle balances clearly. Create or join a group, log expenses, see who owes whom, and record payments that the other person confirms. Everything syncs through Firebase and keeps working offline thanks to Firestore's persistent cache.

<!--
📸 Add screenshots here, e.g.:
<p align="center">
  <img src="docs/screenshots/dashboard.png" width="220" />
  <img src="docs/screenshots/add-expense.png" width="220" />
  <img src="docs/screenshots/settle-up.png" width="220" />
</p>
-->

## ✨ Features

<table>
<tr>
<td width="50%" valign="top">

### 🔐 Accounts
- Email/password registration and login
- Google sign-in
- Password reset via Firebase Authentication
- Profile and account information

### 👥 Groups
- Create, edit, leave, and delete groups
- Join with a six-character invitation code
- Owner-controlled member removal
- Owner-controlled invitation-code regeneration

### 🧾 Expenses
- Organized by group and category
- **Equal**, **custom-amount**, and **percentage** splits
- Exact centavo calculations for Philippine Peso

</td>
<td width="50%" valign="top">

### ⚖️ Balances & Settlements
- Dynamic member balance summaries
- Greedy debt simplification into direct payments
- Pending, confirmed, rejected, and canceled flows
- GCash, Maya, cash, bank transfer, and other methods

### 🔔 Notifications
- Expense and settlement activity alerts
- Mark one or all notifications as read

### 📶 Experience
- Offline support with sync status messaging
- Bottom navigation on compact screens
- Navigation rail on larger screens

</td>
</tr>
</table>

## 🧰 Technology Stack

| Area | Technology |
| --- | --- |
| **Language** | Kotlin |
| **UI** | Jetpack Compose, Material 3 |
| **Architecture** | MVVM-style ViewModels, repositories, manual dependency container |
| **Navigation** | Navigation Compose with type-safe routes |
| **State** | Kotlin Flow and Compose `StateFlow` collection |
| **Authentication** | Firebase Authentication, Google Credential Manager |
| **Database** | Cloud Firestore |
| **Offline support** | Firestore persistent local cache |
| **Currency** | Long integer centavos with exact parsing and formatting |
| **Build** | Gradle Kotlin DSL, Android Gradle Plugin 9.5.3 |
| **Testing** | JUnit, AndroidX Espresso, Compose UI Test |

## 🚀 Getting Started

### Prerequisites

- Android Studio with support for the current Android Gradle Plugin
- JDK 17
- Android SDK with API 37
- An Android device or emulator running API 26 or newer
- A Firebase project with Authentication and Cloud Firestore enabled
- Internet access for initial Firebase setup and synchronization

| Setting | Value |
| --- | --- |
| Minimum SDK | 26 |
| Target / compile SDK | 37 |
| Application ID | `com.example.explit` |
| Gradle | 9.9.1 |

### 1. Clone the repository

```bash
git clone <repository-url>
cd Explit
```

### 2. Open the project

Open the repository root in Android Studio and let Gradle sync finish.

### 3. Configure Firebase

The app requires Firebase services registered with the package name `com.example.explit`.

1. Create or select a Firebase project.
2. Add an Android app using `com.example.explit` as the package name.
3. Register your debug signing certificate SHA-1 if you plan to use Google sign-in.
4. Download `google-services.json`.
5. Place it at `app/google-services.json`.
6. In Firebase Authentication, enable **Email/password** and **Google**.
7. In the Firebase Console, create a **Cloud Firestore** database.

> [!NOTE]
> If Google sign-in is configured, Android Studio builds the Google API configuration from `google-services.json`. A SHA-1 mismatch or missing OAuth configuration can cause a sign-in cancellation or credential error.

### 4. Configure Firestore security

> [!WARNING]
> Never deploy with open or test-mode rules. Use rules that restrict data by authenticated user ID and group membership.

Your rules should cover:

- Users may read and update only their own profile.
- Users may read groups they belong to.
- Only group owners may edit ownership settings or remove members.
- Expense and settlement reads/writes are limited to active group members.
- Notification documents are readable only by their recipient.

Firestore persistent cache is initialized in `AppContainer.kt`, so recent data stays available between sessions and during spotty connectivity.

### 5. Run the app

Select an emulator or device in Android Studio and run the `app` configuration, or build from the command line:

<details open>
<summary><b>Windows</b></summary>

```powershell
.\gradlew.bat assembleDebug
```

</details>

<details open>
<summary><b>macOS / Linux</b></summary>

```bash
./gradlew assembleDebug
```

</details>

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 🗄️ Firebase Collections

| Collection | Purpose |
| --- | --- |
| `users` | User profile and authentication-provider metadata |
| `groups` | Group details, member IDs, member summaries, and invitation code |
| `expenses` | Expense records and exact individual shares |
| `settlements` | Payment proposals and confirmation/rejection state |
| `notifications` | User-facing expense, group, and settlement notifications |

Collection names are centralized in `FirestoreCollections.kt`.

## 🧮 How the Money Math Works

Explit avoids floating-point currency arithmetic. All amounts are stored and calculated as **integer Philippine Peso centavos**.

| Display | Stored value |
| --- | --- |
| ₱1.00 | `100` |
| ₱250.75 | `25,075` |
| ₱1,000.00 | `100,000` |

### Expense splitting

| Method | How it works |
| --- | --- |
| **Equal** | Divides the total into base shares and distributes remainder centavos deterministically. The payer receives the remainder position last. |
| **Custom amounts** | Every assigned share must be non-negative, and active shares must sum exactly to the total. |
| **Percentage** | Percentages convert to basis points (`100.00%` = `10,000`). Hamilton's largest-remainder method preserves the exact total. |

### Group balances

```text
Net = amount paid
    − assigned expense shares
    + confirmed payments paid
    − confirmed payments received
```

- 🟢 **Positive** balance: the member should receive money.
- 🔴 **Negative** balance: the member owes money.
- Confirmed settlements offset the original expense balances.
- Deleted expenses are excluded from calculations.

### Debt simplification

`DebtSimplifier` pairs the largest debtor with the largest creditor and repeats until all balances are cleared. This greedy approach reduces everything to direct payments, but it does not guarantee a mathematically unique result.

## 🏗️ Architecture

```mermaid
flowchart TD
    UI["UI layer<br/>Compose screens · Material 3 · adaptive navigation"]
    VM["ViewModel layer<br/>screen state · user actions · loading/error"]
    REPO["Repository layer<br/>Auth · Groups · Expenses · Settlements · Notifications"]
    DOMAIN["Domain layer<br/>models · ExpenseSplitter · BalanceCalculator · DebtSimplifier"]
    FB[("Firebase<br/>Authentication + Firestore")]

    UI --> VM --> REPO --> FB
    VM --> DOMAIN
    REPO --> DOMAIN
```

| Layer | Responsibilities |
| --- | --- |
| **UI** | Jetpack Compose screens, Material 3 components, responsive bottom-bar / navigation-rail layout |
| **ViewModel** | Screen state and user actions, coroutine-based async work, snackbar and loading/error state |
| **Repository** | Firebase Authentication and Firestore operations, realtime `Flow` subscriptions, notification creation and responses |
| **Domain** | Data models, expense splitting, balance calculation, settlement simplification |

`ExplitApplication` creates `AppContainer`, which lazily provides Firebase services and repositories to the activity and ViewModels.

<details>
<summary><b>📁 Project structure</b></summary>

```text
app/src/main/java/com/example/explit/
├── MainActivity.kt
├── ExplitApplication.kt
├── data/
│   ├── firebase/
│   │   └── FirestoreCollections.kt
│   └── repository/
│       ├── AuthRepository.kt
│       ├── ExpenseRepository.kt
│       ├── GroupRepository.kt
│       ├── NotificationRepository.kt
│       └── SettlementRepository.kt
├── di/
│   └── AppContainer.kt
├── domain/
│   ├── calculator/
│   │   ├── BalanceCalculator.kt
│   │   ├── DebtSimplifier.kt
│   │   └── ExpenseSplitter.kt
│   └── model/
│       ├── AppNotification.kt
│       ├── Expense.kt
│       ├── Group.kt
│       ├── MemberBalance.kt
│       ├── Settlement.kt
│       └── User.kt
├── ui/
│   ├── components/
│   ├── navigation/
│   ├── screens/
│   │   ├── auth/
│   │   ├── dashboard/
│   │   ├── expenses/
│   │   ├── groups/
│   │   ├── notification/
│   │   ├── profile/
│   │   └── settlements/
│   └── theme/
└── utils/
    ├── CurrencyFormatter.kt
    └── InviteCodeGenerator.kt
```

</details>

## 📴 Offline Behavior

Explit enables Firestore's persistent local cache. Reads and writes continue while offline, and pending writes sync once connectivity returns. An offline sync banner shows the current connection state.

> [!NOTE]
> Firebase Authentication and Firestore still need a successful initial authenticated session and network access to synchronize new data.

## 🧪 Testing

**JVM unit tests**

```bash
# Windows
.\gradlew.bat testDebugUnitTest

# macOS / Linux
./gradlew testDebugUnitTest
```

**Connected Android tests**

```bash
# Windows
.\gradlew.bat connectedDebugAndroidTest

# macOS / Linux
./gradlew connectedDebugAndroidTest
```

Existing calculation tests cover uneven equal splits, custom split validation, percentage remainder distribution, zero-sum group balances, and debt simplification with settlement simulation.

## 📦 Build Variants

Standard Android variants are available: `debug` and `release`. For a release build, provide the project's signing configuration before generating an installable APK or app bundle.

## 🔒 Security Notes

- Do not grant Firestore test-mode access to production data.
- Validate group membership and ownership in Firestore security rules.
- Protect notification documents from unauthorized reads.
- Keep Firebase configuration and signing credentials private where applicable.
- `google-services.json` contains client configuration, not a server secret, but your Firestore security rules remain the actual authorization boundary.
- Review and configure backup and device-data rules before production release.

## 🛠️ Troubleshooting

<details>
<summary><b>Firebase authentication is not working</b></summary>

- Confirm the package name is `com.example.explit`.
- Confirm the email/password and Google providers are enabled.
- Replace `app/google-services.json` with the configuration from the correct Firebase project.
- Register the correct debug SHA-1 certificate for Google sign-in.

</details>

<details>
<summary><b>Gradle or SDK errors</b></summary>

- Use JDK 17.
- Install Android SDK API 37 in Android Studio's SDK Manager.
- Sync Gradle after changing SDK or dependency configuration.
- Restart the Gradle daemon if stale configuration is cached:

  ```powershell
  .\gradlew.bat --stop
  ```

</details>

<details>
<summary><b>Firestore permission denied</b></summary>

- Confirm the user is signed in.
- Confirm security rules allow the requested collection and operation.
- Confirm the user belongs to the target group.
- For owner-only operations, confirm the signed-in UID matches `ownerId`.

</details>

<details>
<summary><b>Google sign-in fails</b></summary>

- Confirm the Google provider is enabled in Firebase.
- Add the correct SHA-1 and SHA-256 certificates to the Firebase app.
- Download a fresh `google-services.json` after changing OAuth settings.
- Verify the emulator or device has Google Play services.

</details>

## 🤝 Contributing

1. Create a focused branch.
2. Follow the existing Kotlin, Compose, and MVVM/repository conventions.
3. Add or update unit tests for calculation or business-rule changes.
4. Run the smallest relevant test suite before opening a pull request.
5. Keep Firestore collection and model changes synchronized with repository code and security rules.

## 📄 License

No license file is currently included in this repository. Before distributing the project publicly or commercially, add an appropriate license and confirm its terms with the project owners.

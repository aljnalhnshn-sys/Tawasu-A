package com.example.ui.localization

interface AppStrings {
    val appName: String
    val appTagline: String
    val continueWithGoogle: String
    val signingIn: String
    val languageToggleLabel: String
    val firebaseNotConfiguredTitle: String
    val firebaseNotConfiguredBody: String
    val viewSetupGuide: String
    val setupGuideTitle: String
    val setupGuideSteps: List<String>
    val close: String
    val retry: String
    val cancel: String
    val save: String
    val edit: String
    val delete: String
    val confirm: String

    // Profile Setup
    val profileSetupTitle: String
    val profileSetupSubtitle: String
    val displayNameLabel: String
    val displayNameHint: String
    val usernameLabel: String
    val usernameHint: String
    val usernameRulesHint: String
    val usernameAvailableHint: String
    val usernameErrorEmpty: String
    val usernameErrorLength: String
    val usernameErrorChars: String
    val usernameErrorTaken: String
    val displayNameErrorEmpty: String
    val completeSetupButton: String
    val chooseAvatar: String
    val googleAvatarOption: String
    val privacyEmailNotice: String

    // Tabs
    val tabChats: String
    val tabSearch: String
    val tabContacts: String
    val tabProfile: String

    // Chats
    val chatsTitle: String
    val noChatsTitle: String
    val noChatsSubtitle: String
    val startSearchingButton: String
    val unreadLabel: String
    val onlineLabel: String
    val lastSeenPrefix: String
    val offlineLabel: String
    val offlineBannerText: String

    // Search & Contacts
    val searchTitle: String
    val searchPlaceholder: String
    val searchEmptyHint: String
    val searchNoResults: String
    val messageAction: String
    val blockAction: String
    val unblockAction: String
    val blockedUsersTitle: String
    val contactsTitle: String
    val noContactsSubtitle: String
    val cannotMessageSelf: String
    val blockedNotice: String

    // Chat Room
    val typeMessageHint: String
    val send: String
    val loadOlderMessages: String
    val noMessagesYet: String
    val messageStatusSending: String
    val messageStatusSent: String
    val messageStatusDelivered: String
    val messageStatusRead: String
    val messageStatusFailed: String
    val tapToRetry: String
    val deleteForMeAction: String
    val deleteMessagePolicyTitle: String
    val deleteMessagePolicyBody: String
    val messageDeletedPlaceholder: String

    // Profile & Settings
    val profileTitle: String
    val editProfileTitle: String
    val themeTitle: String
    val themeSystem: String
    val themeLight: String
    val themeDark: String
    val languageTitle: String
    val securityTransparencyTitle: String
    val securityTransparencyBody: String
    val signOut: String
    val deleteAccount: String
    val deleteAccountConfirmTitle: String
    val deleteAccountConfirmBody: String
}

object ArabicStrings : AppStrings {
    override val appName = "تواصل"
    override val appTagline = "تواصل مع أصدقائك فورًا عبر اسم المستخدم، بأمان وخصوصية دون مشاركة رقم هاتفك."
    override val continueWithGoogle = "المتابعة باستخدام Google"
    override val signingIn = "جاري تسجيل الدخول..."
    override val languageToggleLabel = "English"
    override val firebaseNotConfiguredTitle = "يلزم ربط مشروع Firebase لتفعيل المراسلة الحقيقية"
    override val firebaseNotConfiguredBody =
        "لم يتم توفير إعدادات Firebase (google-services.json) بعد. لا تُستخدم بيانات وهمية لمحاكاة المراسلة؛ أضف ملف التكوين وفعّل Google Sign-In وCloud Firestore لتشغيل النظام فعليًا على الخطة المجانية."
    override val viewSetupGuide = "عرض خطوات إعداد Firebase"
    override val setupGuideTitle = "متطلبات تشغيل تواصل على Firebase Spark"
    override val setupGuideSteps = listOf(
        "1. أنشئ مشروعًا مجانيًا (Spark) في Firebase Console وأضف تطبيق Android بالمعرّف com.aistudio.tawasol.xkpqrm مع بصمات SHA-1 وSHA-256.",
        "2. حمّل ملف google-services.json وضعه داخل مجلد app/ في المشروع.",
        "3. فعّل مزوّد Google Sign-In داخل Firebase Authentication.",
        "4. أنشئ قاعدة بيانات Cloud Firestore وانشر ملف firestore.rules لحماية المستخدمين وأسماء المستخدمين والمحادثات."
    )
    override val close = "إغلاق"
    override val retry = "إعادة المحاولة"
    override val cancel = "إلغاء"
    override val save = "حفظ"
    override val edit = "تعديل"
    override val delete = "حذف"
    override val confirm = "تأكيد"

    override val profileSetupTitle = "إعداد ملفك الشخصي"
    override val profileSetupSubtitle = "اختر اسمًا ظاهرًا واسم مستخدم فريدًا ليعثر عليك الآخرون بسهولة."
    override val displayNameLabel = "الاسم الظاهر"
    override val displayNameHint = "مثال: سارة أحمد"
    override val usernameLabel = "اسم المستخدم (Username)"
    override val usernameHint = "مثال: sara_ahmed"
    override val usernameRulesHint = "أحرف إنجليزية وأرقام والشرطة السفلية (_) فقط، من 3 إلى 20 حرفًا."
    override val usernameAvailableHint = "صيغة اسم المستخدم صالحة وموحّدة: @"
    override val usernameErrorEmpty = "يرجى إدخال اسم المستخدم."
    override val usernameErrorLength = "يجب أن يتكون اسم المستخدم من 3 إلى 20 حرفًا."
    override val usernameErrorChars = "يُسمح فقط بالأحرف الإنجليزية (a-z, A-Z) والأرقام (0-9) والشرطة السفلية (_)."
    override val usernameErrorTaken = "اسم المستخدم محجوز بالفعل، اختر اسمًا آخر."
    override val displayNameErrorEmpty = "يرجى إدخال الاسم الظاهر."
    override val completeSetupButton = "حفظ والمتابعة"
    override val chooseAvatar = "مظهر الصورة الرمزية"
    override val googleAvatarOption = "صورة Google"
    override val privacyEmailNotice = "بريدك الإلكتروني محفوظ بشكل خاص ولا يظهر في نتائج البحث للآخرين."

    override val tabChats = "المحادثات"
    override val tabSearch = "البحث"
    override val tabContacts = "المستخدمون"
    override val tabProfile = "حسابي"

    override val chatsTitle = "المحادثات"
    override val noChatsTitle = "لا توجد محادثات بعد"
    override val noChatsSubtitle = "ابحث عن أصدقائك عبر اسم المستخدم الفريد وابدأ محادثتك الأولى فورًا."
    override val startSearchingButton = "ابحث عن مستخدم"
    override val unreadLabel = "غير مقروءة"
    override val onlineLabel = "متصل الآن"
    override val lastSeenPrefix = "آخر ظهور "
    override val offlineLabel = "غير متصل"
    override val offlineBannerText = "لا يوجد اتصال بالإنترنت — سيتم إرسال الرسائل المعلقة عند إعادة المحاولة."

    override val searchTitle = "البحث عن الأشخاص"
    override val searchPlaceholder = "ابحث عن اسم المستخدم"
    override val searchEmptyHint = "اكتب اسم المستخدم الكامل أو بدايته للبحث بأمان دون كشف البريد الإلكتروني."
    override val searchNoResults = "لم يتم العثور على مستخدم مطابق."
    override val messageAction = "مراسلة"
    override val blockAction = "حظر"
    override val unblockAction = "إلغاء الحظر"
    override val blockedUsersTitle = "الحسابات المحظورة"
    override val contactsTitle = "المستخدمون"
    override val noContactsSubtitle = "لا يوجد مستخدمون مسجلون آخرون حاليًا."
    override val cannotMessageSelf = "لا يمكنك مراسلة حسابك الشخصي."
    override val blockedNotice = "تم حظر التواصل بين هذا الحساب وحسابك."

    override val typeMessageHint = "اكتب رسالة..."
    override val send = "إرسال"
    override val loadOlderMessages = "تحميل رسائل أقدم"
    override val noMessagesYet = "ابدأ المحادثة بإرسال رسالة."
    override val messageStatusSending = "جاري الإرسال"
    override val messageStatusSent = "تم الإرسال"
    override val messageStatusDelivered = "تم الاستلام"
    override val messageStatusRead = "تمت القراءة"
    override val messageStatusFailed = "فشل الإرسال"
    override val tapToRetry = "اضغط لإعادة المحاولة"
    override val deleteForMeAction = "حذف من جهازي"
    override val deleteMessagePolicyTitle = "سياسة حذف الرسالة"
    override val deleteMessagePolicyBody =
        "سيتم إخفاء هذه الرسالة من سجل المحادثة على حسابك فقط، وتبقى محفوظة لدى الطرف الآخر."
    override val messageDeletedPlaceholder = "تم حذف هذه الرسالة من جهازك"

    override val profileTitle = "الملف الشخصي والإعدادات"
    override val editProfileTitle = "تعديل الاسم والمظهر"
    override val themeTitle = "المظهر"
    override val themeSystem = "تلقائي"
    override val themeLight = "فاتح"
    override val themeDark = "داكن"
    override val languageTitle = "اللغة"
    override val securityTransparencyTitle = "الخصوصية والتحديث اللحظي"
    override val securityTransparencyBody =
        "يعتمد التطبيق على Firebase Authentication وCloud Firestore (الخطة المجانية) لحفظ المحادثات وتحديثها لحظيًا أثناء استخدام التطبيق، مع حماية الوصول عبر قواعد الأمان."
    override val signOut = "تسجيل الخروج"
    override val deleteAccount = "حذف الحساب"
    override val deleteAccountConfirmTitle = "تأكيد حذف الحساب"
    override val deleteAccountConfirmBody =
        "سيؤدي حذف الحساب إلى إزالة ملفك الشخصي وحجز اسم المستخدم والبيانات الخاصة بك من قاعدة البيانات."
}

object EnglishStrings : AppStrings {
    override val appName = "TAWASOL"
    override val appTagline = "Connect instantly via unique usernames, without sharing your phone number."
    override val continueWithGoogle = "Continue with Google"
    override val signingIn = "Signing in..."
    override val languageToggleLabel = "العربية"
    override val firebaseNotConfiguredTitle = "Firebase Setup Required for Live Messaging"
    override val firebaseNotConfiguredBody =
        "Firebase configuration (google-services.json) is not connected yet. No fake messaging data is simulated; configure Google Sign-In and Cloud Firestore to enable live chats."
    override val viewSetupGuide = "View Firebase Setup Steps"
    override val setupGuideTitle = "TAWASOL Firebase Spark Setup Guide"
    override val setupGuideSteps = listOf(
        "1. Create a free (Spark) Firebase project and register Android package com.aistudio.tawasol.xkpqrm with SHA-1 and SHA-256 fingerprints.",
        "2. Download google-services.json and place it in app/.",
        "3. Enable Google Sign-In in Firebase Authentication.",
        "4. Provision Cloud Firestore and deploy firestore.rules to enforce participant-only chat access and atomic username reservations."
    )
    override val close = "Close"
    override val retry = "Retry"
    override val cancel = "Cancel"
    override val save = "Save"
    override val edit = "Edit"
    override val delete = "Delete"
    override val confirm = "Confirm"

    override val profileSetupTitle = "Set Up Your Profile"
    override val profileSetupSubtitle = "Choose a display name and a unique username so people can find you."
    override val displayNameLabel = "Display Name"
    override val displayNameHint = "e.g. Sara Ahmed"
    override val usernameLabel = "Username"
    override val usernameHint = "e.g. sara_ahmed"
    override val usernameRulesHint = "English letters, digits, and underscore (_) only, 3 to 20 characters."
    override val usernameAvailableHint = "Valid normalized username: @"
    override val usernameErrorEmpty = "Please enter a username."
    override val usernameErrorLength = "Username must be between 3 and 20 characters."
    override val usernameErrorChars = "Only English letters (a-z, A-Z), digits (0-9), and underscore (_) are allowed."
    override val usernameErrorTaken = "This username is already taken."
    override val displayNameErrorEmpty = "Please enter a display name."
    override val completeSetupButton = "Save & Continue"
    override val chooseAvatar = "Avatar Style"
    override val googleAvatarOption = "Google Photo"
    override val privacyEmailNotice = "Your email address is kept private and is never searchable by other users."

    override val tabChats = "Chats"
    override val tabSearch = "Search"
    override val tabContacts = "Contacts"
    override val tabProfile = "Profile"

    override val chatsTitle = "Chats"
    override val noChatsTitle = "No Conversations Yet"
    override val noChatsSubtitle = "Search for people by their unique username to start messaging."
    override val startSearchingButton = "Search Users"
    override val unreadLabel = "Unread"
    override val onlineLabel = "Online"
    override val lastSeenPrefix = "Last seen "
    override val offlineLabel = "Offline"
    override val offlineBannerText = "You are offline — failed messages can be retried once connected."

    override val searchTitle = "Find People"
    override val searchPlaceholder = "Find by username"
    override val searchEmptyHint = "Enter an exact or prefix username to search safely without exposing emails."
    override val searchNoResults = "No matching users found."
    override val messageAction = "Message"
    override val blockAction = "Block"
    override val unblockAction = "Unblock"
    override val blockedUsersTitle = "Blocked Accounts"
    override val contactsTitle = "Contacts"
    override val noContactsSubtitle = "No other registered users are available yet."
    override val cannotMessageSelf = "You cannot message your own account."
    override val blockedNotice = "Communication is blocked between you and this account."

    override val typeMessageHint = "Type a message..."
    override val send = "Send"
    override val loadOlderMessages = "Load older messages"
    override val noMessagesYet = "Say hello to start the conversation."
    override val messageStatusSending = "Sending"
    override val messageStatusSent = "Sent"
    override val messageStatusDelivered = "Delivered"
    override val messageStatusRead = "Read"
    override val messageStatusFailed = "Failed"
    override val tapToRetry = "Tap to retry"
    override val deleteForMeAction = "Delete for me"
    override val deleteMessagePolicyTitle = "Message Deletion Policy"
    override val deleteMessagePolicyBody =
        "This hides the message only from your own chat history. The other participant keeps their copy."
    override val messageDeletedPlaceholder = "You deleted this message"

    override val profileTitle = "Profile & Settings"
    override val editProfileTitle = "Edit Name & Avatar"
    override val themeTitle = "Appearance"
    override val themeSystem = "System"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val languageTitle = "Language"
    override val securityTransparencyTitle = "Privacy & Real-Time Messaging"
    override val securityTransparencyBody =
        "Powered by Firebase Authentication and Cloud Firestore (free Spark tier) for real-time in-app messaging and persistent chat history, protected by Firestore Security Rules."
    override val signOut = "Sign Out"
    override val deleteAccount = "Delete Account"
    override val deleteAccountConfirmTitle = "Confirm Account Deletion"
    override val deleteAccountConfirmBody =
        "Deleting your account removes your public profile, username reservation, and private account records."
}

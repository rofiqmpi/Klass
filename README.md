# Klass

Mymensingh Polytechnic Institute-এর class routine app — Flutter দিয়ে নতুন করে বানানো।
Android ও iOS (ভবিষ্যতে desktop/macOS একই code থেকে)। Website নেই।

## ফিচার
- Sign Up / Login (আগের background image অপরিবর্তিত), Google sign-in
- Admin (database-এ আগে থেকে সংরক্ষিত), Teacher (admin অনুমোদন লাগবে), Student
- BTEB Diploma in Engineering (Probidhan-2022) fixed subject তালিকা (178টি)
- Room/Lab যোগ-বদল (admin), Teacher-এর পছন্দের subject
- Routine Generator: ছবি চেপে ধরে routine তৈরি (clash ছাড়া)
- Notice, Theme (হালকা/গাঢ়/রং), Update notification

## Database
Firebase project `klassmpi`, Firestore database `signinklass` (আগেরটাই, মুছা হয়নি)।
Rules: `firestore.rules` — Firebase console-এ publish করতে হবে।

## Build
GitHub Actions (`.github/workflows/build-release.yml`) master-এ push হলেই
release APK বানিয়ে GitHub Release-এ দেয়।

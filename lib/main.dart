import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:http/http.dart' as http;
import 'package:url_launcher/url_launcher.dart';

const appVersion = '2.1.0';
FirebaseFirestore get db => FirebaseFirestore.instanceFor(
    app: Firebase.app(), databaseId: 'signinklass');

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await Firebase.initializeApp();
  await initUpdateNotifications();
  final prefs = await SharedPreferences.getInstance();
  runApp(KlassApp(prefs: prefs));
}

class KlassApp extends StatefulWidget {
  final SharedPreferences prefs;
  const KlassApp({super.key, required this.prefs});
  @override
  State<KlassApp> createState() => _KlassAppState();
}

class _KlassAppState extends State<KlassApp> {
  late ThemeMode _mode;
  late Color _accent;
  static const accents = [
    Color(0xFF2563EB), Color(0xFF0F766E), Color(0xFF7C3AED),
    Color(0xFFE02424), Color(0xFFF59E0B), Color(0xFF0EA5E9),
  ];
  @override
  void initState() {
    super.initState();
    _mode = ThemeMode.values[widget.prefs.getInt('themeMode') ?? ThemeMode.light.index];
    _accent = accents[widget.prefs.getInt('accent') ?? 0];
  }

  void setTheme(ThemeMode m, Color a) {
    setState(() { _mode = m; _accent = a; });
    widget.prefs.setInt('themeMode', m.index);
    widget.prefs.setInt('accent', accents.indexOf(a));
  }

  ThemeData _theme(Brightness b) {
    final cs = ColorScheme.fromSeed(seedColor: _accent, brightness: b);
    final dark = b == Brightness.dark;
    return ThemeData(
      useMaterial3: true,
      brightness: b,
      colorScheme: cs,
      scaffoldBackgroundColor: dark ? const Color(0xFF0A101D) : const Color(0xFFFFFFFF),
      appBarTheme: AppBarTheme(
        backgroundColor: dark ? const Color(0xFF0A101D) : const Color(0xFFFFFFFF),
        foregroundColor: dark ? const Color(0xFFF8FAFC) : const Color(0xFF0F172A),
        elevation: 0, scrolledUnderElevation: 0.5,
        centerTitle: false,
        titleTextStyle: TextStyle(fontSize: 20, fontWeight: FontWeight.w700,
            color: dark ? const Color(0xFFF8FAFC) : const Color(0xFF0F172A), letterSpacing: -0.3),
      ),
      cardTheme: CardThemeData(
        elevation: 0,
        color: dark ? const Color(0xFF131D30) : const Color(0xFFF1F5FB),
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16),
            side: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF))),
      ),
      listTileTheme: const ListTileThemeData(
        contentPadding: EdgeInsets.symmetric(horizontal: 18, vertical: 6),
        titleTextStyle: TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: dark ? const Color(0xFF131D30) : Colors.white,
        contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 17),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(16),
            borderSide: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF))),
        enabledBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(16),
            borderSide: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF))),
        focusedBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(16),
            borderSide: BorderSide(color: cs.primary, width: 1.6)),
      ),
      filledButtonTheme: FilledButtonThemeData(style: FilledButton.styleFrom(
        minimumSize: const Size.fromHeight(52),
        backgroundColor: const Color(0xFF2563EB),
        foregroundColor: dark ? const Color(0xFFF8FAFC) : const Color(0xFF0F172A),
        shape: const RoundedRectangleBorder(borderRadius: BorderRadius.circular(16),
            side: BorderSide(color: Color(0xFFC9D2DE))),
        textStyle: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
      )),
      outlinedButtonTheme: OutlinedButtonThemeData(style: OutlinedButton.styleFrom(
        minimumSize: const Size.fromHeight(52),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
        side: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF)),
        textStyle: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
      )),
      segmentedButtonTheme: SegmentedButtonThemeData(style: SegmentedButton.styleFrom(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
        selectedBackgroundColor: const Color(0xFF2563EB),
        selectedForegroundColor: Colors.white,
      )),
      chipTheme: ChipThemeData(
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
        side: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF)),
        backgroundColor: dark ? const Color(0xFF131D30) : Colors.white,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: dark ? const Color(0xFF131D30) : Colors.white,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16),
            side: BorderSide(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF))),
      ),
      floatingActionButtonTheme: const FloatingActionButtonThemeData(
        backgroundColor: Color(0xFF2563EB), foregroundColor: Colors.white,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: dark ? const Color(0xFF0A101D) : Colors.white,
        indicatorColor: Colors.transparent,
        elevation: 0, height: 68,
        labelTextStyle: WidgetStateProperty.all(
            const TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
      ),
      dividerTheme: DividerThemeData(
          color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF), thickness: 1),
      textTheme: const TextTheme(
        headlineMedium: TextStyle(fontSize: 26, fontWeight: FontWeight.w800, letterSpacing: -0.4),
        titleMedium: TextStyle(fontSize: 16, fontWeight: FontWeight.w700),
        bodyMedium: TextStyle(fontSize: 15, height: 1.45),
      ),
    );
  }

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'Klass',
        debugShowCheckedModeBanner: false,
        themeMode: _mode,
        theme: _theme(Brightness.light),
        darkTheme: _theme(Brightness.dark),
        home: AuthGate(onTheme: setTheme, mode: _mode, accent: _accent),
      );
}

class B64Image extends StatelessWidget {
  final String asset;
  final BoxFit? fit;
  final double? width, height;
  const B64Image(this.asset, {super.key, this.fit, this.width, this.height});
  @override
  Widget build(BuildContext context) => FutureBuilder<String>(
        future: rootBundle.loadString(asset),
        builder: (_, snap) => snap.hasData
            ? Image.memory(base64Decode(snap.data!.trim()),
                fit: fit, width: width, height: height)
            : SizedBox(width: width, height: height),
      );
}

// ---------- Models ----------
class Subject {
  final String id, title, code, lab, credit;
  final int theory, practical, block;
  final Map<String, List<String>> deptSemesters;
  Subject.fromJson(Map<String, dynamic> j)
      : id = j['id'], title = j['title'], code = j['code'],
        lab = j['lab'] ?? '', credit = '${j['credit']}',
        theory = j['theory'] ?? 0, practical = j['practical'] ?? 0,
        block = j['block'] ?? 0,
        deptSemesters = (j['deptSemesters'] as Map).map(
            (k, v) => MapEntry('$k', (v as List).map((e) => '$e').toList()));
}

Future<List<Subject>> loadSubjects() async {
  final raw = await rootBundle.loadString('assets/subjects.json');
  return (jsonDecode(raw) as List)
      .map((e) => Subject.fromJson(e as Map<String, dynamic>))
      .toList();
}

class Profile {
  final String email, name, category, status, department, semester;
  final List<String> preferred;
  Profile(this.email, Map<String, dynamic> d)
      : name = d['name'] ?? email,
        category = (d['category'] ?? 'STUDENT').toString().toUpperCase(),
        status = (d['status'] ?? 'APPROVED').toString().toUpperCase(),
        department = d['department'] ?? '',
        semester = d['semester'] ?? '',
        preferred =
            ((d['preferred_subjects'] as List?) ?? []).map((e) => '$e').toList();
  bool get isAdmin => category == 'ADMIN';
  bool get isTeacher => category == 'TEACHER';
  bool get approved => status == 'APPROVED' || isAdmin;
}

// ---------- Auth ----------
class AuthGate extends StatelessWidget {
  final void Function(ThemeMode, Color) onTheme;
  final ThemeMode mode;
  final Color accent;
  const AuthGate(
      {super.key, required this.onTheme, required this.mode, required this.accent});
  @override
  Widget build(BuildContext context) =>
      StreamBuilder<User?>(
        stream: FirebaseAuth.instance.authStateChanges(),
        builder: (context, snap) {
          if (snap.connectionState == ConnectionState.waiting) {
            return const Scaffold(body: Center(child: CircularProgressIndicator()));
          }
          final user = snap.data;
          if (user == null || user.email == null) return WelcomeScreen(onTheme: onTheme, mode: mode, accent: accent);
          return FutureBuilder<DocumentSnapshot<Map<String, dynamic>>>(
            future: db.collection('users').doc(user.email!.toLowerCase()).get(),
            builder: (context, s) {
              if (s.hasError) {
                return Scaffold(body: Center(child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: Column(mainAxisSize: MainAxisSize.min, children: [
                    const Icon(Icons.cloud_off_outlined, size: 48),
                    const SizedBox(height: 16),
                    const Text('তথ্য লোড করা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।',
                        textAlign: TextAlign.center),
                    const SizedBox(height: 20),
                    FilledButton(onPressed: () => FirebaseAuth.instance.signOut(),
                        child: const Text('আবার লগইন করুন')),
                  ]))));
              }
              if (!s.hasData) {
                return const Scaffold(
                    body: Center(child: CircularProgressIndicator()));
              }
              final data = s.data!.data();
              if (data == null) return CompleteProfile(user: user);
              final p = Profile(user.email!.toLowerCase(), data);
              if (!p.approved) return const PendingScreen();
              return HomeShell(
                  profile: p, onTheme: onTheme, mode: mode, accent: accent);
            },
          );
        },
      );
}

class AuthBackground extends StatelessWidget {
  final Widget child;
  final bool welcome;
  const AuthBackground({super.key, required this.child, this.welcome = false});
  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final bg = welcome
        ? (dark ? 'assets/welcome_bg_dark.webp.b64' : 'assets/welcome_bg_light.webp.b64')
        : (dark ? 'assets/login_bg_dark.webp.b64' : 'assets/login_bg_light.webp.b64');
    return Scaffold(body: Stack(fit: StackFit.expand, children: [
      B64Image(bg, fit: BoxFit.fill),
      SafeArea(child: child),
    ]));
  }
}

class KlassLogo extends StatelessWidget {
  final double size;
  const KlassLogo({super.key, this.size = 84});
  @override
  Widget build(BuildContext context) => Stack(alignment: Alignment.topCenter, children: [
        Transform.translate(offset: const Offset(0, 2.5),
            child: Container(width: size, height: size,
                decoration: const BoxDecoration(shape: BoxShape.circle,
                    color: Color(0xFF1D4ED8)))),
        ClipOval(child: B64Image('assets/splash_logo.webp.b64',
            fit: BoxFit.cover, width: size, height: size)),
      ]);
}

class WelcomeScreen extends StatefulWidget {
  final void Function(ThemeMode, Color) onTheme;
  final ThemeMode mode;
  final Color accent;
  const WelcomeScreen({super.key, required this.onTheme, required this.mode, required this.accent});
  @override
  State<WelcomeScreen> createState() => _WelcomeScreenState();
}

class _WelcomeScreenState extends State<WelcomeScreen> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => checkUpdate(context));
  }

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final onBg = dark ? const Color(0xFFF8FAFC) : const Color(0xFF0F172A);
    // Original Kotlin Welcome: fullscreen background, 72dp circular logo,
    // institute name 22sp, quote 20sp extra-light, 84% 3D support/start buttons.
    return AuthBackground(welcome: true, child: Stack(children: [
      Positioned(top: 28, right: 16, child: Row(mainAxisSize: MainAxisSize.min, children: [
        _cornerBtn(dark, dark ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
            left: true,
            onTap: () => widget.onTheme(dark ? ThemeMode.light : ThemeMode.dark, widget.accent)),
        const SizedBox(width: 1),
        _cornerBtn(dark, Icons.login, left: false,
            onTap: () => Navigator.push(context,
                MaterialPageRoute(builder: (_) => const LoginScreen()))),
      ])),
      Column(children: [
        Padding(padding: const EdgeInsets.fromLTRB(24, 44, 24, 0),
          child: Column(children: [
            const KlassLogo(size: 72),
            const SizedBox(height: 14),
            Text('ময়মনসিংহ সরকারি\nপলিটেকনিক ইনস্টিটিউট',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 22, height: 30 / 22,
                    fontWeight: FontWeight.bold, color: onBg)),
          ])),
        const Spacer(),
        Padding(padding: const EdgeInsets.fromLTRB(36, 0, 36, 24),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Text("ফোকাস মানে হলো হাজারটা ভালো আইডিয়াকে 'না' বলা। আর সেই একটা 'হ্যাঁ'-এর জন্য শেষ পর্যন্ত লড়ে যাওয়া।",
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 20, height: 22 / 20,
                    fontWeight: FontWeight.w200, color: onBg.withValues(alpha: 0.88))),
            const SizedBox(height: 60),
            FractionallySizedBox(widthFactor: 0.84, child: SizedBox(height: 51,
              child: Row(crossAxisAlignment: CrossAxisAlignment.end, children: [
                Expanded(child: _btn3d(
                  label: 'সাপোর্ট', icon: Icons.help_outline,
                  face: dark ? const Color(0xFF1E293B) : Colors.white,
                  base: const Color(0xFF94A3B8), fg: onBg, left: true,
                  onTap: () => showDialog(context: context, builder: (_) => AlertDialog(
                      title: const Text('হেল্প ও সাপোর্ট'),
                      content: const Text('MPI Klass • সহায়তা ও তথ্য কেন্দ্র\n\n'
                          'শিক্ষার্থী, শিক্ষক ও প্রশাসনের সকল একাডেমিক কার্যক্রম সহজ, '
                          'দ্রুত ও ডিজিটাল করার জন্য নির্মিত স্মার্ট ক্লাসরুম প্ল্যাটফর্ম।'),
                      actions: [TextButton(onPressed: () => Navigator.pop(context),
                          child: const Text('বন্ধ করুন'))])))),
                const SizedBox(width: 1),
                Expanded(child: _btn3d(
                  label: 'শুরু করুন', icon: Icons.arrow_forward,
                  face: const Color(0xFF8CB9D9), base: const Color(0xFF8E7864),
                  fg: const Color(0xFF1E293B), left: false,
                  onTap: () => Navigator.push(context,
                      MaterialPageRoute(builder: (_) => const SignUpScreen())))),
              ]))),
            const SizedBox(height: 14),
            GestureDetector(
              onTap: () => showDialog(context: context, builder: (_) => AlertDialog(
                  title: const Text('টার্মস অ্যান্ড কন্ডিশন'),
                  content: const Text('Klass শুধুমাত্র ময়মনসিংহ সরকারি পলিটেকনিক '
                      'ইনস্টিটিউটের শিক্ষার্থী, শিক্ষক ও প্রশাসনের একাডেমিক কাজে ব্যবহারের জন্য।'),
                  actions: [TextButton(onPressed: () => Navigator.pop(context),
                      child: const Text('বন্ধ করুন'))])),
              child: Text('টার্মস অ্যান্ড কন্ডিশন',
                  style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500,
                      decoration: TextDecoration.underline,
                      color: onBg.withValues(alpha: 0.75)))),
          ])),
      ]),
    ]));
  }

  Widget _cornerBtn(bool dark, IconData icon,
      {required bool left, required VoidCallback onTap}) =>
    GestureDetector(onTap: onTap, child: Container(width: 36, height: 36,
      decoration: BoxDecoration(
        color: dark ? const Color(0xFF1E293B) : Colors.white,
        border: Border.all(color: const Color(0xFF94A3B8), width: 0.5),
        borderRadius: BorderRadius.only(
          topLeft: Radius.circular(left ? 10 : 0),
          bottomLeft: Radius.circular(left ? 10 : 0),
          topRight: Radius.circular(left ? 0 : 10),
          bottomRight: Radius.circular(left ? 0 : 10))),
      child: Icon(icon, size: 18)));

  Widget _btn3d({required String label, required IconData icon,
      required Color face, required Color base, required Color fg,
      required bool left, required VoidCallback onTap}) {
    final radius = BorderRadius.only(
      topLeft: Radius.circular(left ? 12 : 0),
      bottomLeft: Radius.circular(left ? 12 : 0),
      topRight: Radius.circular(left ? 0 : 12),
      bottomRight: Radius.circular(left ? 0 : 12));
    return GestureDetector(onTap: onTap, child: Stack(children: [
      Positioned.fill(top: 3, child: Container(
          decoration: BoxDecoration(color: base, borderRadius: radius))),
      Container(height: 48, alignment: Alignment.center,
        decoration: BoxDecoration(color: face, borderRadius: radius,
            border: Border.all(color: base, width: 0.5)),
        child: Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          Icon(icon, size: 16, color: fg),
          const SizedBox(width: 6),
          Text(label, style: TextStyle(fontSize: 14.5,
              fontWeight: FontWeight.w600, color: fg)),
        ])),
    ]));
  }
}

String authErrorBn(Object e) {
  final t = e.toString();
  if (t.contains('ApiException: 10') || t.contains('DEVELOPER_ERROR'))
    return 'Google sign-in সেটআপে সমস্যা (SHA-1 মিলছে না)। অ্যাডমিনকে জানান।';
  if (t.contains('network') || t.contains('NETWORK'))
    return 'ইন্টারনেট সংযোগ নেই। সংযোগ দেখে আবার চেষ্টা করুন।';
  if (e is FirebaseAuthException) {
    switch (e.code) {
      case 'invalid-credential': case 'wrong-password': case 'user-not-found':
        return 'Email বা password ভুল। Google দিয়ে তৈরি অ্যাকাউন্ট হলে Google দিয়ে প্রবেশ করুন।';
      case 'email-already-in-use': return 'এই email দিয়ে অ্যাকাউন্ট আছে। লগইন করুন।';
      case 'weak-password': return 'Password অন্তত ৬ অক্ষরের দিন।';
      case 'invalid-email': return 'সঠিক email দিন।';
      case 'too-many-requests': return 'অনেকবার চেষ্টা হয়েছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।';
      case 'network-request-failed': return 'ইন্টারনেট সংযোগ নেই।';
      case 'operation-not-allowed': return 'এই sign-in পদ্ধতি বন্ধ আছে। অ্যাডমিনকে জানান।';
    }
  }
  return 'ব্যর্থ হয়েছে: $e';
}

Future<void> googleSignIn(BuildContext context) async {
  try {
    final g = await GoogleSignIn(
      serverClientId:
          '222835012832-fpnnunot5qnbb6rqkjmg420htbgmhpcf.apps.googleusercontent.com',
    ).signIn();
    if (g == null) {
      if (context.mounted) snack(context, 'Google sign-in বাতিল করা হয়েছে।');
      return;
    }
    final auth = await g.authentication;
    if (auth.idToken == null) {
      if (context.mounted)
        snack(context, 'Google থেকে পরিচয় পাওয়া যায়নি। আবার চেষ্টা করুন।');
      return;
    }
    await FirebaseAuth.instance.signInWithCredential(
        GoogleAuthProvider.credential(
            accessToken: auth.accessToken, idToken: auth.idToken));
    if (context.mounted) Navigator.popUntil(context, (r) => r.isFirst);
  } catch (e) {
    if (context.mounted) snack(context, authErrorBn(e));
  }
}

void snack(BuildContext c, String m) =>
    ScaffoldMessenger.of(c).showSnackBar(SnackBar(content: Text(m)));

class _AuthCard extends StatelessWidget {
  final String title;
  final List<Widget> children;
  const _AuthCard(this.title, this.children);
  @override
  Widget build(BuildContext context) => AuthBackground(
        child: SingleChildScrollView(
          padding: const EdgeInsets.fromLTRB(20, 32, 20, 24),
          child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const Center(child: KlassLogo(size: 84)),
            const SizedBox(height: 18),
            Text(title,
                textAlign: TextAlign.center,
                style: Theme.of(context)
                    .textTheme
                    .headlineMedium
                    ?.copyWith(fontWeight: FontWeight.w700)),
            const SizedBox(height: 24),
            ...children,
          ]),
        ),
      );
}

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});
  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final email = TextEditingController(), pass = TextEditingController();
  bool busy = false;
  Future<void> login() async {
    setState(() => busy = true);
    try {
      await FirebaseAuth.instance.signInWithEmailAndPassword(
          email: email.text.trim(), password: pass.text);
      if (mounted) Navigator.popUntil(context, (r) => r.isFirst);
    } on FirebaseAuthException catch (e) {
      if (mounted) snack(context, authErrorBn(e));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => _AuthCard('লগইন', [
        TextField(
            controller: email,
            keyboardType: TextInputType.emailAddress,
            decoration: const InputDecoration(
                labelText: 'Email', prefixIcon: Icon(Icons.email_outlined))),
        const SizedBox(height: 12),
        TextField(
            controller: pass,
            obscureText: true,
            decoration: const InputDecoration(
                labelText: 'Password', prefixIcon: Icon(Icons.lock_outline))),
        const SizedBox(height: 20),
        FilledButton(
            onPressed: busy ? null : login,
            child: Text(busy ? 'অপেক্ষা করুন…' : 'লগইন')),
        const SizedBox(height: 12),
        OutlinedButton.icon(
            style: OutlinedButton.styleFrom(
                minimumSize: const Size.fromHeight(50)),
            onPressed: () => googleSignIn(context),
            icon: const Icon(Icons.account_circle_outlined),
            label: const Text('Google দিয়ে প্রবেশ')),
        TextButton(
            onPressed: () => Navigator.pushReplacement(context,
                MaterialPageRoute(builder: (_) => const SignUpScreen())),
            child: const Text('অ্যাকাউন্ট নেই? সাইন আপ করুন')),
      ]);
}

class SignUpScreen extends StatefulWidget {
  const SignUpScreen({super.key});
  @override
  State<SignUpScreen> createState() => _SignUpScreenState();
}

class _SignUpScreenState extends State<SignUpScreen> {
  final name = TextEditingController(),
      email = TextEditingController(),
      pass = TextEditingController();
  String role = 'STUDENT', dept = 'CST', sem = '১ম সেমিস্টার';
  bool busy = false;
  static const depts = ['CST', 'CT', 'ET', 'ENT', 'MT', 'PT', 'EMT'];
  static const sems = [
    '১ম সেমিস্টার', '২য় সেমিস্টার', '৩য় সেমিস্টার', '৪র্থ সেমিস্টার',
    '৫ম সেমিস্টার', '৬ষ্ঠ সেমিস্টার', '৭ম সেমিস্টার'
  ];

  Future<void> signUp() async {
    setState(() => busy = true);
    try {
      final cred = await FirebaseAuth.instance
          .createUserWithEmailAndPassword(
              email: email.text.trim(), password: pass.text);
      await db.collection('users').doc(email.text.trim().toLowerCase()).set({
        'name': name.text.trim(),
        'email': email.text.trim().toLowerCase(),
        'category': role,
        'status': role == 'TEACHER' ? 'PENDING' : 'APPROVED',
        'enabled': true,
        'department': dept,
        'semester': sem,
        'provider': 'email',
        'updated_at': FieldValue.serverTimestamp(),
      });
      await cred.user?.updateDisplayName(name.text.trim());
      if (mounted) Navigator.popUntil(context, (r) => r.isFirst);
    } on FirebaseAuthException catch (e) {
      if (mounted) snack(context, authErrorBn(e));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => _AuthCard('সাইন আপ', [
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          B64Image(role == 'TEACHER' ? 'assets/role_teacher.webp.b64' : 'assets/role_student.webp.b64',
              width: 96, height: 96, fit: BoxFit.contain),
        ]),
        const SizedBox(height: 8),
        SegmentedButton<String>(
          segments: const [
            ButtonSegment(value: 'STUDENT', label: Text('শিক্ষার্থী')),
            ButtonSegment(value: 'TEACHER', label: Text('শিক্ষক')),
          ],
          selected: {role},
          onSelectionChanged: (s) => setState(() => role = s.first),
        ),
        const SizedBox(height: 16),
        TextField(
            controller: name,
            decoration: const InputDecoration(
                labelText: 'নাম', prefixIcon: Icon(Icons.person_outline))),
        const SizedBox(height: 12),
        TextField(
            controller: email,
            keyboardType: TextInputType.emailAddress,
            decoration: const InputDecoration(
                labelText: 'Email', prefixIcon: Icon(Icons.email_outlined))),
        const SizedBox(height: 12),
        TextField(
            controller: pass,
            obscureText: true,
            decoration: const InputDecoration(
                labelText: 'Password', prefixIcon: Icon(Icons.lock_outline))),
        const SizedBox(height: 12),
        Row(children: [
          Expanded(
              child: DropdownButtonFormField<String>(
                  value: dept,
                  decoration: const InputDecoration(labelText: 'বিভাগ'),
                  items: depts
                      .map((d) => DropdownMenuItem(value: d, child: Text(d)))
                      .toList(),
                  onChanged: (v) => setState(() => dept = v!))),
          const SizedBox(width: 12),
          Expanded(
              child: DropdownButtonFormField<String>(
                  value: sem,
                  decoration: const InputDecoration(labelText: 'সেমিস্টার'),
                  items: sems
                      .map((d) => DropdownMenuItem(value: d, child: Text(d)))
                      .toList(),
                  onChanged: (v) => setState(() => sem = v!))),
        ]),
        const SizedBox(height: 20),
        FilledButton(
            onPressed: busy ? null : signUp,
            child: Text(busy ? 'অপেক্ষা করুন…' : 'সাইন আপ')),
        const SizedBox(height: 12),
        OutlinedButton.icon(
            style: OutlinedButton.styleFrom(
                minimumSize: const Size.fromHeight(50)),
            onPressed: () => googleSignIn(context),
            icon: const Icon(Icons.account_circle_outlined),
            label: const Text('Google দিয়ে প্রবেশ')),
        TextButton(
            onPressed: () => Navigator.pushReplacement(context,
                MaterialPageRoute(builder: (_) => const LoginScreen())),
            child: const Text('অ্যাকাউন্ট আছে? লগইন করুন')),
      ]);
}

class CompleteProfile extends StatefulWidget {
  final User user;
  const CompleteProfile({super.key, required this.user});
  @override
  State<CompleteProfile> createState() => _CompleteProfileState();
}

class _CompleteProfileState extends State<CompleteProfile> {
  String role = 'STUDENT', dept = 'CST', sem = '১ম সেমিস্টার';
  @override
  Widget build(BuildContext context) => _AuthCard('প্রোফাইল সম্পূর্ণ করুন', [
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          B64Image(role == 'TEACHER' ? 'assets/role_teacher.webp.b64' : 'assets/role_student.webp.b64',
              width: 96, height: 96, fit: BoxFit.contain),
        ]),
        const SizedBox(height: 8),
        SegmentedButton<String>(
          segments: const [
            ButtonSegment(value: 'STUDENT', label: Text('শিক্ষার্থী')),
            ButtonSegment(value: 'TEACHER', label: Text('শিক্ষক')),
          ],
          selected: {role},
          onSelectionChanged: (s) => setState(() => role = s.first),
        ),
        const SizedBox(height: 16),
        DropdownButtonFormField<String>(
            value: dept,
            decoration: const InputDecoration(labelText: 'বিভাগ'),
            items: _SignUpScreenState.depts
                .map((d) => DropdownMenuItem(value: d, child: Text(d)))
                .toList(),
            onChanged: (v) => setState(() => dept = v!)),
        const SizedBox(height: 12),
        DropdownButtonFormField<String>(
            value: sem,
            decoration: const InputDecoration(labelText: 'সেমিস্টার'),
            items: _SignUpScreenState.sems
                .map((d) => DropdownMenuItem(value: d, child: Text(d)))
                .toList(),
            onChanged: (v) => setState(() => sem = v!)),
        const SizedBox(height: 20),
        FilledButton(
            onPressed: () async {
              await db
                  .collection('users')
                  .doc(widget.user.email!.toLowerCase())
                  .set({
                'name': widget.user.displayName ?? '',
                'email': widget.user.email!.toLowerCase(),
                'category': role,
                'status': role == 'TEACHER' ? 'PENDING' : 'APPROVED',
                'enabled': true,
                'department': dept,
                'semester': sem,
                'provider': 'google',
                'updated_at': FieldValue.serverTimestamp(),
              });
              if (mounted) setState(() {});
            },
            child: const Text('সংরক্ষণ করুন')),
      ]);
}

class PendingScreen extends StatelessWidget {
  const PendingScreen({super.key});
  @override
  Widget build(BuildContext context) => Scaffold(
        body: Center(
            child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            const Icon(Icons.hourglass_top, size: 64),
            const SizedBox(height: 16),
            const Text('অনুমোদনের অপেক্ষায়',
                style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700)),
            const SizedBox(height: 8),
            const Text('Admin অনুমোদন দিলে প্রবেশ করতে পারবেন।',
                textAlign: TextAlign.center),
            const SizedBox(height: 20),
            FilledButton(
                onPressed: () => FirebaseAuth.instance.signOut(),
                child: const Text('লগআউট')),
          ]),
        )),
      );
}

// Mason-style boxed icon button + icon tile
class BoxedIcon extends StatelessWidget {
  final IconData icon; final VoidCallback? onTap; final String? label;
  const BoxedIcon(this.icon, {super.key, this.onTap, this.label});
  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    return InkWell(onTap: onTap, child: Container(
      width: label == null ? 42 : null, height: 42,
      padding: label == null ? EdgeInsets.zero : const EdgeInsets.symmetric(horizontal: 10),
      alignment: Alignment.center,
      decoration: BoxDecoration(
        color: dark ? const Color(0xFF131D30) : const Color(0xFFF1F5FB),
        border: Border.all(color: dark ? const Color(0xFF27364F) : const Color(0xFFDCE4EF))),
      child: label == null ? Icon(icon, size: 20) : Text(label!,
          style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600))));
  }
}

class IconTile extends StatelessWidget {
  final IconData icon; final Color color; final String? text;
  const IconTile(this.icon, this.color, {super.key, this.text});
  @override
  Widget build(BuildContext context) => Container(
    width: 62, height: 62, alignment: Alignment.center,
    decoration: BoxDecoration(color: color.withValues(alpha: 0.16),
        borderRadius: BorderRadius.circular(14)),
    child: text != null
        ? Text(text!, style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800, color: color))
        : Icon(icon, size: 30, color: color));
}

// ---------- Home ----------
class HomeShell extends StatefulWidget {
  final Profile profile;
  final void Function(ThemeMode, Color) onTheme;
  final ThemeMode mode;
  final Color accent;
  const HomeShell(
      {super.key,
      required this.profile,
      required this.onTheme,
      required this.mode,
      required this.accent});
  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int tab = 0;
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => checkUpdate(context));
  }

  @override
  Widget build(BuildContext context) {
    final p = widget.profile;
    final pages = [
      Dashboard(profile: p),
      RoutineView(profile: p),
      Notices(profile: p),
      MoreMenu(
          profile: p,
          onTheme: widget.onTheme,
          mode: widget.mode,
          accent: widget.accent),
    ];
    return Scaffold(
      appBar: AppBar(
        titleSpacing: 12,
        title: Row(children: [
          const KlassLogo(size: 38),
          const SizedBox(width: 8),
          RichText(text: TextSpan(
            style: TextStyle(fontSize: 26, fontWeight: FontWeight.w900,
                color: Theme.of(context).brightness == Brightness.dark
                    ? Colors.white : const Color(0xFF0F172A)),
            children: const [
              TextSpan(text: 'K', style: TextStyle(color: Color(0xFF2563EB))),
              TextSpan(text: 'LASS'),
            ])),
        ]),
        actions: [
          const BoxedIcon(Icons.translate, label: 'বাংলা'),
          BoxedIcon(Icons.notifications_outlined,
              onTap: () => setState(() => tab = 2)),
          BoxedIcon(
              Theme.of(context).brightness == Brightness.dark
                  ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
              onTap: () => widget.onTheme(
                  Theme.of(context).brightness == Brightness.dark
                      ? ThemeMode.light : ThemeMode.dark, widget.accent)),
          BoxedIcon(Icons.settings_outlined,
              onTap: () => setState(() => tab = 3)),
          const SizedBox(width: 12),
        ],
      ),
      body: pages[tab],
      bottomNavigationBar: Column(mainAxisSize: MainAxisSize.min, children: [
        Container(width: double.infinity,
          padding: const EdgeInsets.symmetric(vertical: 5),
          decoration: BoxDecoration(border: Border(top: BorderSide(
              color: Theme.of(context).brightness == Brightness.dark
                  ? const Color(0xFF27364F) : const Color(0xFFDCE4EF)))),
          child: const Text('Klass • Mymensingh Polytechnic Institute',
              textAlign: TextAlign.center,
              style: TextStyle(fontSize: 11, color: Color(0xFF7A8699)))),
        NavigationBar(
        selectedIndex: tab,
        onDestinationSelected: (i) => setState(() => tab = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), label: 'হোম'),
          NavigationDestination(
              icon: Icon(Icons.calendar_month_outlined), label: 'রুটিন'),
          NavigationDestination(
              icon: Icon(Icons.campaign_outlined), label: 'নোটিশ'),
          NavigationDestination(icon: Icon(Icons.menu), label: 'মেনু'),
        ],
        ),
      ]),
    );
  }
}


// ---------- In-app update ----------
bool _updateChecked = false;
const _notifyChannel = MethodChannel('klass/notifications');

Future<void> initUpdateNotifications() async {
  try {
    await _notifyChannel.invokeMethod('requestPermission');
  } catch (_) {}
}

bool isNewerVersion(String latest, String current) {
  List<int> v(String x) => x
      .replaceAll('v', '')
      .split(RegExp(r'[.+-]'))
      .map((e) => int.tryParse(e) ?? 0)
      .toList();
  final a = v(latest), b = v(current);
  for (var i = 0; i < 3; i++) {
    final ai = i < a.length ? a[i] : 0;
    final bi = i < b.length ? b[i] : 0;
    if (ai != bi) return ai > bi;
  }
  return false;
}

Future<String?> fetchLatestVersion() async {
  // Primary: GitHub API. Fallback: releases/latest redirect target,
  // which works even when the unauthenticated API rate limit is hit.
  try {
    final r = await http.get(
        Uri.parse('https://api.github.com/repos/rofiqmpi/Klass/releases/latest'),
        headers: {'Accept': 'application/vnd.github+json'});
    if (r.statusCode == 200) {
      final tag = (jsonDecode(r.body)['tag_name'] ?? '').toString();
      if (tag.isNotEmpty) return tag.replaceAll('v', '');
    }
  } catch (_) {}
  try {
    final req = http.Request('GET',
        Uri.parse('https://github.com/rofiqmpi/Klass/releases/latest'))
      ..followRedirects = false;
    final r = await http.Client().send(req);
    final loc = r.headers['location'] ?? '';
    final m = RegExp(r'/tag/v?([0-9]+\.[0-9]+\.[0-9]+)').firstMatch(loc);
    if (m != null) return m.group(1);
  } catch (_) {}
  return null;
}

Future<void> checkUpdate(BuildContext context, {bool manual = false}) async {
  if (_updateChecked && !manual) return;
  _updateChecked = true;
  final latest = await fetchLatestVersion();
  if (latest == null || !context.mounted) {
    if (manual && context.mounted) snack(context, 'আপডেট যাচাই করা যায়নি');
    return;
  }
  if (!isNewerVersion(latest, appVersion)) {
    if (manual && context.mounted) {
      snack(context, 'Klass $appVersion — সর্বশেষ version-ই আছে');
    }
    return;
  }
  try {
    await _notifyChannel.invokeMethod('show', {
      'title': 'Klass নতুন আপডেট',
      'body': 'Klass $latest পাওয়া যাচ্ছে। আপডেট করুন।',
    });
  } catch (_) {}
  if (!context.mounted) return;
  showDialog(
      context: context,
      builder: (dialogContext) => AlertDialog(
            title: const Text('নতুন আপডেট'),
            content: Text('Klass $latest পাওয়া যাচ্ছে। এখনই আপডেট করুন।'),
            actions: [
              TextButton(
                  onPressed: () => Navigator.pop(dialogContext),
                  child: const Text('পরে')),
              FilledButton(
                  onPressed: () => launchUrl(
                      Uri.parse(
                          'https://github.com/rofiqmpi/Klass/releases/latest'),
                      mode: LaunchMode.externalApplication),
                  child: const Text('আপডেট')),
            ],
          ));
}

class Dashboard extends StatelessWidget {
  final Profile profile;
  const Dashboard({super.key, required this.profile});
  @override
  Widget build(BuildContext context) {
    final tiles = <(IconData, String, String, Color, Widget)>[
      (Icons.menu_book_outlined, 'বিষয়সমূহ', 'BTEB প্রবিধানের সব বিষয়', const Color(0xFFE86A17), const SubjectsScreen()),
      (Icons.meeting_room_outlined, 'রুম ও ল্যাব', 'ক্লাসরুম ও ল্যাব রুমের তালিকা', const Color(0xFF2563EB), RoomsScreen(profile: profile)),
      (Icons.people_outline, 'শিক্ষকবৃন্দ', 'শিক্ষক ও পছন্দের বিষয়', const Color(0xFF0E7C86), TeachersScreen(profile: profile)),
      if (profile.isAdmin)
        (Icons.auto_awesome_outlined, 'রুটিন তৈরি', 'স্বয়ংক্রিয় ক্লাস রুটিন তৈরি', const Color(0xFFB4232A), const GeneratorScreen()),
      (Icons.calendar_month_outlined, 'রুটিন', 'প্রকাশিত ক্লাস রুটিন', const Color(0xFF5B4CAD), RoutineView(profile: profile)),
      (Icons.campaign_outlined, 'নোটিশ', 'প্রতিষ্ঠানের নোটিশসমূহ', const Color(0xFF8A6D00), Notices(profile: profile)),
    ];
    final dark = Theme.of(context).brightness == Brightness.dark;
    return ListView(padding: const EdgeInsets.fromLTRB(12, 8, 12, 16), children: [
      Card(child: ListTile(
        leading: IconTile(Icons.person_outline, const Color(0xFF2563EB),
            text: profile.name.isEmpty ? 'K' : profile.name.characters.first.toUpperCase()),
        title: Text(profile.name, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w800)),
        subtitle: Text('${profile.category} • ${profile.department} ${profile.semester}'),
        trailing: const Icon(Icons.chevron_right),
      )),
      const SizedBox(height: 12),
      for (final t in tiles) ...[
        Card(child: Padding(padding: const EdgeInsets.all(14),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              IconTile(t.$1, t.$4),
              const SizedBox(width: 14),
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(t.$2, style: const TextStyle(fontSize: 20, fontWeight: FontWeight.w800)),
                const SizedBox(height: 3),
                Text(t.$3, style: const TextStyle(fontSize: 14, color: Color(0xFF7A8699))),
              ])),
              const Icon(Icons.chevron_right),
            ]),
            const SizedBox(height: 14),
            Row(children: [
              const Icon(Icons.download_outlined, size: 18, color: Color(0xFF7A8699)),
              const SizedBox(width: 6),
              Text('v$appVersion', style: const TextStyle(fontSize: 14, color: Color(0xFF7A8699))),
              const SizedBox(width: 16),
              Expanded(child: FilledButton(
                onPressed: () => Navigator.push(context,
                    MaterialPageRoute(builder: (_) => t.$5)),
                child: const Text('খুলুন'))),
            ]),
          ]))),
        const SizedBox(height: 12),
      ],
    ]);
  }
}

class MoreMenu extends StatelessWidget {
  final Profile profile;
  final void Function(ThemeMode, Color) onTheme;
  final ThemeMode mode;
  final Color accent;
  const MoreMenu(
      {super.key,
      required this.profile,
      required this.onTheme,
      required this.mode,
      required this.accent});
  @override
  Widget build(BuildContext context) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
              child: Column(children: [
            ListTile(
                leading: const Icon(Icons.palette_outlined),
                title: const Text('থিম'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => Navigator.push(
                    context,
                    MaterialPageRoute(
                        builder: (_) => ThemeScreen(
                            onTheme: onTheme, mode: mode, accent: accent)))),
            const Divider(height: 1),
            ListTile(
                leading: const Icon(Icons.system_update_outlined),
                title: const Text('আপডেট যাচাই করুন'),
                subtitle: Text('বর্তমান সংস্করণ $appVersion'),
                trailing: const Icon(Icons.chevron_right),
                onTap: () => checkUpdate(context, manual: true)),
            const Divider(height: 1),
            ListTile(
                leading: const Icon(Icons.logout),
                title: const Text('লগআউট'),
                onTap: () async {
                  await GoogleSignIn().signOut();
                  await FirebaseAuth.instance.signOut();
                }),
          ])),
        ],
      );
}

class ThemeScreen extends StatefulWidget {
  final void Function(ThemeMode, Color) onTheme;
  final ThemeMode mode;
  final Color accent;
  const ThemeScreen(
      {super.key, required this.onTheme, required this.mode, required this.accent});
  @override
  State<ThemeScreen> createState() => _ThemeScreenState();
}

class _ThemeScreenState extends State<ThemeScreen> {
  late ThemeMode mode = widget.mode;
  late Color accent = widget.accent;
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('থিম')),
        body: ListView(padding: const EdgeInsets.all(16), children: [
          Card(
              child: Column(children: [
            for (final (m, label, icon) in [
              (ThemeMode.system, 'সিস্টেম', Icons.phone_android_outlined),
              (ThemeMode.light, 'হালকা', Icons.light_mode_outlined),
              (ThemeMode.dark, 'গাঢ়', Icons.dark_mode_outlined),
            ])
              RadioListTile<ThemeMode>(
                value: m,
                groupValue: mode,
                secondary: Icon(icon),
                title: Text(label),
                onChanged: (v) {
                  setState(() => mode = v!);
                  widget.onTheme(mode, accent);
                },
              ),
          ])),
          const SizedBox(height: 16),
          Card(
              child: Padding(
            padding: const EdgeInsets.all(16),
            child: Wrap(spacing: 14, children: [
              for (final c in _KlassAppState.accents)
                GestureDetector(
                  onTap: () {
                    setState(() => accent = c);
                    widget.onTheme(mode, accent);
                  },
                  child: Container(width: 48, height: 48, decoration: BoxDecoration(color: c, shape: BoxShape.circle),
                    child: accent == c
                        ? const Icon(Icons.check, color: Colors.white)
                        : null),
                ),
            ]),
          )),
        ]),
      );
}

// ---------- Subjects ----------
class SubjectsScreen extends StatefulWidget {
  const SubjectsScreen({super.key});
  @override
  State<SubjectsScreen> createState() => _SubjectsScreenState();
}

class _SubjectsScreenState extends State<SubjectsScreen> {
  String q = '', dept = 'সব', sem = 'সব';
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('বিষয়সমূহ')),
        body: FutureBuilder<List<Subject>>(
          future: loadSubjects(),
          builder: (context, snap) {
            if (!snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final list = snap.data!.where((s) {
              final okQ = q.isEmpty ||
                  s.title.toLowerCase().contains(q) ||
                  s.code.contains(q);
              final okD = dept == 'সব' || s.deptSemesters.containsKey(dept);
              final okS = sem == 'সব' ||
                  s.deptSemesters.values.any((v) => v.contains(sem));
              return okQ && okD && okS;
            }).toList();
            return Column(children: [
              Padding(
                padding: const EdgeInsets.all(16),
                child: Column(children: [
                  TextField(
                      decoration: const InputDecoration(
                          hintText: 'বিষয় বা কোড খুঁজুন',
                          prefixIcon: Icon(Icons.search)),
                      onChanged: (v) => setState(() => q = v.toLowerCase())),
                  const SizedBox(height: 10),
                  Row(children: [
                    Expanded(child: _drop(['সব', ..._SignUpScreenState.depts],
                        dept, (v) => setState(() => dept = v))),
                    const SizedBox(width: 10),
                    Expanded(child: _drop(['সব', ..._SignUpScreenState.sems],
                        sem, (v) => setState(() => sem = v))),
                  ]),
                ]),
              ),
              Expanded(
                child: ListView.builder(
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  itemCount: list.length,
                  itemBuilder: (_, i) {
                    final s = list[i];
                    return Padding(padding: const EdgeInsets.only(bottom: 10), child: Card(
                        child: ListTile(
                      leading: IconTile(Icons.menu_book_outlined, const Color(0xFFE86A17), text: s.code.substring(0, 2)),
                      title: Text(s.title,
                          style: const TextStyle(fontWeight: FontWeight.w600)),
                      subtitle: Text(
                          '${s.code} • থিওরি ${s.theory} • প্র্যাকটিক্যাল ${s.practical}'
                          '${s.lab.isEmpty ? '' : ' • ${s.lab} ল্যাব'}'),
                    )));
                  },
                ),
              ),
            ]);
          },
        ),
      );

  Widget _drop(List<String> items, String value, void Function(String) f) =>
      DropdownButtonFormField<String>(
          value: value,
          items: items
              .map((d) => DropdownMenuItem(value: d, child: Text(d)))
              .toList(),
          onChanged: (v) => f(v!));
}

// ---------- Rooms ----------
class RoomsScreen extends StatelessWidget {
  final Profile profile;
  const RoomsScreen({super.key, required this.profile});
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('রুম ও ল্যাব')),
        floatingActionButton: profile.isAdmin
            ? FloatingActionButton(
                onPressed: () => roomDialog(context, null),
                child: const Icon(Icons.add))
            : null,
        body: StreamBuilder<QuerySnapshot<Map<String, dynamic>>>(
          stream: db.collection('classrooms').snapshots(),
          builder: (context, snap) {
            if (!snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final docs = snap.data!.docs;
            if (docs.isEmpty) return const Center(child: Text('কোনো রুম নেই'));
            return ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: docs.length,
              itemBuilder: (_, i) {
                final d = docs[i].data();
                return Card(
                    child: ListTile(
                  leading: IconTile(d['room_type'] == 'LAB'
                      ? Icons.science_outlined
                      : Icons.meeting_room_outlined, const Color(0xFF2563EB)),
                  title: Text('${d['room_number'] ?? docs[i].id}',
                      style: const TextStyle(fontWeight: FontWeight.w600)),
                  subtitle: Text(
                      '${d['room_type'] ?? ''} ${d['lab_specialty'] ?? ''} • ${d['building_or_floor'] ?? ''} • ধারণক্ষমতা ${d['capacity'] ?? ''}'),
                  trailing: profile.isAdmin
                      ? IconButton(
                          icon: const Icon(Icons.edit_outlined),
                          onPressed: () => roomDialog(context, docs[i]))
                      : null,
                ));
              },
            );
          },
        ),
      );

  void roomDialog(
      BuildContext context, DocumentSnapshot<Map<String, dynamic>>? doc) {
    final d = doc?.data() ?? {};
    final number = TextEditingController(text: '${d['room_number'] ?? ''}');
    final building =
        TextEditingController(text: '${d['building_or_floor'] ?? ''}');
    final capacity = TextEditingController(text: '${d['capacity'] ?? 40}');
    var type = (d['room_type'] ?? 'THEORY').toString();
    var lab = (d['lab_specialty'] ?? 'COMPUTER').toString();
    showDialog(
        context: context,
        builder: (ctx) => StatefulBuilder(
              builder: (ctx, set) => AlertDialog(
                title: Text(doc == null ? 'রুম যোগ করুন' : 'রুম বদলান'),
                content: SingleChildScrollView(
                    child: Column(mainAxisSize: MainAxisSize.min, children: [
                  TextField(
                      controller: number,
                      decoration:
                          const InputDecoration(labelText: 'রুম নম্বর/নাম')),
                  const SizedBox(height: 10),
                  TextField(
                      controller: building,
                      decoration:
                          const InputDecoration(labelText: 'ভবন/তলা')),
                  const SizedBox(height: 10),
                  TextField(
                      controller: capacity,
                      keyboardType: TextInputType.number,
                      decoration:
                          const InputDecoration(labelText: 'ধারণক্ষমতা')),
                  const SizedBox(height: 10),
                  DropdownButtonFormField<String>(
                      value: type,
                      decoration: const InputDecoration(labelText: 'ধরন'),
                      items: const [
                        DropdownMenuItem(value: 'THEORY', child: Text('ক্লাসরুম')),
                        DropdownMenuItem(value: 'LAB', child: Text('ল্যাব')),
                      ],
                      onChanged: (v) => set(() => type = v!)),
                  if (type == 'LAB') ...[
                    const SizedBox(height: 10),
                    DropdownButtonFormField<String>(
                        value: lab,
                        decoration: const InputDecoration(labelText: 'ল্যাবের ধরন'),
                        items: const [
                          'COMPUTER', 'CIVIL', 'ELECTRONICS', 'MECHANICAL',
                          'ELECTRICAL', 'BIOMEDICAL', 'POWER_AUTO', 'DRAWING',
                          'GENERAL', 'PHYSICS', 'CHEMISTRY'
                        ]
                            .map((e) =>
                                DropdownMenuItem(value: e, child: Text(e)))
                            .toList(),
                        onChanged: (v) => set(() => lab = v!)),
                  ],
                ])),
                actions: [
                  if (doc != null)
                    TextButton(
                        onPressed: () async {
                          await doc.reference.delete();
                          if (ctx.mounted) Navigator.pop(ctx);
                        },
                        child: const Text('মুছুন')),
                  TextButton(
                      onPressed: () => Navigator.pop(ctx),
                      child: const Text('বাতিল')),
                  FilledButton(
                      onPressed: () async {
                        final data = {
                          'room_number': number.text.trim(),
                          'building_or_floor': building.text.trim(),
                          'capacity': int.tryParse(capacity.text) ?? 40,
                          'room_type': type,
                          'lab_specialty': type == 'LAB' ? lab : '',
                          'department': 'ALL',
                          'updated_at': FieldValue.serverTimestamp(),
                        };
                        if (doc == null) {
                          await db.collection('classrooms').add(data);
                        } else {
                          await doc.reference.set(data, SetOptions(merge: true));
                        }
                        if (ctx.mounted) Navigator.pop(ctx);
                      },
                      child: const Text('সংরক্ষণ')),
                ],
              ),
            ));
  }
}

// ---------- Teachers ----------
class TeachersScreen extends StatelessWidget {
  final Profile profile;
  const TeachersScreen({super.key, required this.profile});
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('শিক্ষকবৃন্দ')),
        body: StreamBuilder<QuerySnapshot<Map<String, dynamic>>>(
          stream: db
              .collection('users')
              .where('category', isEqualTo: 'TEACHER')
              .snapshots(),
          builder: (context, snap) {
            if (!snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final docs = snap.data!.docs;
            if (docs.isEmpty) return const Center(child: Text('কোনো শিক্ষক নেই'));
            return ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: docs.length,
              itemBuilder: (_, i) {
                final d = docs[i].data();
                final email = docs[i].id;
                final canEdit = profile.isAdmin || profile.email == email;
                return Card(
                    child: ListTile(
                  leading: IconTile(Icons.person_outline, const Color(0xFF0E7C86),
                      text: (d['name'] ?? 'T').toString().characters.first),
                  title: Text('${d['name'] ?? email}',
                      style: const TextStyle(fontWeight: FontWeight.w600)),
                  subtitle: Text(
                      '${d['department'] ?? ''} • ${d['status'] ?? ''}\nপছন্দ: ${((d['preferred_subjects'] as List?) ?? []).join(', ')}'),
                  isThreeLine: true,
                  trailing: canEdit
                      ? IconButton(
                          icon: const Icon(Icons.edit_outlined),
                          onPressed: () => editTeacher(context, docs[i]))
                      : null,
                ));
              },
            );
          },
        ),
      );

  void editTeacher(
      BuildContext context, DocumentSnapshot<Map<String, dynamic>> doc) {
    final d = doc.data()!;
    final name = TextEditingController(text: '${d['name'] ?? ''}');
    var dept = (d['department'] ?? 'CST').toString();
    if (!_SignUpScreenState.depts.contains(dept)) dept = 'CST';
    var status = (d['status'] ?? 'PENDING').toString();
    final preferred =
        ((d['preferred_subjects'] as List?) ?? []).map((e) => '$e').toSet();
    showDialog(
        context: context,
        builder: (ctx) => StatefulBuilder(
              builder: (ctx, set) => AlertDialog(
                title: const Text('শিক্ষকের তথ্য'),
                content: SizedBox(
                  width: double.maxFinite,
                  child: SingleChildScrollView(
                      child: Column(mainAxisSize: MainAxisSize.min, children: [
                    TextField(
                        controller: name,
                        decoration: const InputDecoration(labelText: 'নাম')),
                    const SizedBox(height: 10),
                    DropdownButtonFormField<String>(
                        value: dept,
                        decoration: const InputDecoration(labelText: 'বিভাগ'),
                        items: _SignUpScreenState.depts
                            .map((e) =>
                                DropdownMenuItem(value: e, child: Text(e)))
                            .toList(),
                        onChanged: (v) => set(() => dept = v!)),
                    if (profile.isAdmin) ...[
                      const SizedBox(height: 10),
                      DropdownButtonFormField<String>(
                          value: status,
                          decoration: const InputDecoration(labelText: 'অবস্থা'),
                          items: const [
                            DropdownMenuItem(
                                value: 'APPROVED', child: Text('অনুমোদিত')),
                            DropdownMenuItem(
                                value: 'PENDING', child: Text('অপেক্ষমাণ')),
                          ],
                          onChanged: (v) => set(() => status = v!)),
                    ],
                    const SizedBox(height: 14),
                    const Align(
                        alignment: Alignment.centerLeft,
                        child: Text('পছন্দের বিষয়',
                            style: TextStyle(fontWeight: FontWeight.w600))),
                    FutureBuilder<List<Subject>>(
                      future: loadSubjects(),
                      builder: (_, snap) {
                        if (!snap.hasData) {
                          return const Padding(
                              padding: EdgeInsets.all(16),
                              child: CircularProgressIndicator());
                        }
                        final subs = snap.data!
                            .where((s) => s.deptSemesters.containsKey(dept))
                            .toList();
                        return Wrap(spacing: 6, runSpacing: 6, children: [
                          for (final s in subs)
                            FilterChip(
                              label: Text('${s.code} ${s.title}',
                                  style: const TextStyle(fontSize: 11)),
                              selected: preferred.contains(s.code),
                              onSelected: (sel) => set(() => sel
                                  ? preferred.add(s.code)
                                  : preferred.remove(s.code)),
                            ),
                        ]);
                      },
                    ),
                  ])),
                ),
                actions: [
                  TextButton(
                      onPressed: () => Navigator.pop(ctx),
                      child: const Text('বাতিল')),
                  FilledButton(
                      onPressed: () async {
                        await doc.reference.set({
                          'name': name.text.trim(),
                          'department': dept,
                          if (profile.isAdmin) 'status': status,
                          'preferred_subjects': preferred.toList(),
                          'updated_at': FieldValue.serverTimestamp(),
                        }, SetOptions(merge: true));
                        if (ctx.mounted) Navigator.pop(ctx);
                      },
                      child: const Text('সংরক্ষণ')),
                ],
              ),
            ));
  }
}

// ---------- Notices ----------
class Notices extends StatelessWidget {
  final Profile profile;
  const Notices({super.key, required this.profile});
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('নোটিশ')),
        floatingActionButton: profile.isAdmin
            ? FloatingActionButton(
                onPressed: () => noticeDialog(context),
                child: const Icon(Icons.add))
            : null,
        body: StreamBuilder<QuerySnapshot<Map<String, dynamic>>>(
          stream: db.collection('notifications').snapshots(),
          builder: (context, snap) {
            if (!snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final docs = snap.data!.docs;
            if (docs.isEmpty) return const Center(child: Text('কোনো নোটিশ নেই'));
            return ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: docs.length,
              itemBuilder: (_, i) {
                final d = docs[i].data();
                return Card(
                    child: ListTile(
                  leading: const IconTile(Icons.campaign_outlined, Color(0xFF8A6D00)),
                  title: Text('${d['title'] ?? 'নোটিশ'}',
                      style: const TextStyle(fontWeight: FontWeight.w600)),
                  subtitle: Text('${d['body'] ?? d['message'] ?? ''}'),
                  trailing: profile.isAdmin
                      ? IconButton(
                          icon: const Icon(Icons.delete_outline),
                          onPressed: () => docs[i].reference.delete())
                      : null,
                ));
              },
            );
          },
        ),
      );

  void noticeDialog(BuildContext context) {
    final title = TextEditingController(), body = TextEditingController();
    showDialog(
        context: context,
        builder: (ctx) => AlertDialog(
              title: const Text('নতুন নোটিশ'),
              content: Column(mainAxisSize: MainAxisSize.min, children: [
                TextField(
                    controller: title,
                    decoration: const InputDecoration(labelText: 'শিরোনাম')),
                const SizedBox(height: 10),
                TextField(
                    controller: body,
                    maxLines: 4,
                    decoration: const InputDecoration(labelText: 'বিবরণ')),
              ]),
              actions: [
                TextButton(
                    onPressed: () => Navigator.pop(ctx),
                    child: const Text('বাতিল')),
                FilledButton(
                    onPressed: () async {
                      await db.collection('notifications').add({
                        'title': title.text.trim(),
                        'body': body.text.trim(),
                        'target_role': 'ALL',
                        'created_at': FieldValue.serverTimestamp(),
                      });
                      if (ctx.mounted) Navigator.pop(ctx);
                    },
                    child: const Text('প্রকাশ করুন')),
              ],
            ));
  }
}

// ---------- Routine engine ----------
const days = ['শনিবার', 'রবিবার', 'সোমবার', 'মঙ্গলবার', 'বুধবার', 'বৃহস্পতিবার'];
const periodsPerDay = 8;

class GeneratorScreen extends StatefulWidget {
  const GeneratorScreen({super.key});
  @override
  State<GeneratorScreen> createState() => _GeneratorScreenState();
}

class _GeneratorScreenState extends State<GeneratorScreen>
    with SingleTickerProviderStateMixin {
  bool generating = false;
  String result = '';
  late final AnimationController pulse = AnimationController(
      vsync: this, duration: const Duration(milliseconds: 900))
    ..repeat(reverse: true);

  Future<void> generate() async {
    if (generating) return;
    setState(() { generating = true; result = 'রুটিন তৈরি হচ্ছে…'; });
    try {
      final subjects = await loadSubjects();
      final roomsSnap = await db.collection('classrooms').get();
      final teachersSnap = await db
          .collection('users')
          .where('category', isEqualTo: 'TEACHER')
          .get();
      final rooms = roomsSnap.docs
          .map((d) => {...d.data(), 'id': d.id})
          .toList();
      final teachers = teachersSnap.docs
          .where((d) =>
              (d.data()['status'] ?? 'APPROVED').toString() == 'APPROVED')
          .map((d) => {...d.data(), 'email': d.id})
          .toList();

      // Groups: dept + semester (shift 1)
      final groups = <String>{};
      for (final s in subjects) {
        s.deptSemesters.forEach((dept, sems) {
          for (final sem in sems) groups.add('$dept|$sem');
        });
      }
      final entries = <Map<String, dynamic>>[];
      final unplaced = <String>[];
      final busyTeacher = <String>{}, busyRoom = <String>{}, busyGroup = <String>{};
      final teacherLoad = <String, int>{};

      String? pickTeacher(Subject s) {
        final cands = teachers
            .where((t) => ((t['preferred_subjects'] as List?) ?? [])
                .map((e) => '$e')
                .contains(s.code))
            .toList()
          ..sort((a, b) => (teacherLoad[a['email']] ?? 0)
              .compareTo(teacherLoad[b['email']] ?? 0));
        return cands.isEmpty ? null : cands.first['email'] as String;
      }

      Map<String, dynamic>? pickRoom(bool practical, String lab) {
        for (final r in rooms) {
          final type = (r['room_type'] ?? 'THEORY').toString();
          if (practical) {
            if (type == 'LAB' &&
                (lab.isEmpty || (r['lab_specialty'] ?? '') == lab)) return r;
          } else if (type != 'LAB') return r;
        }
        return null;
      }

      for (final group in groups) {
        final parts = group.split('|');
        final dept = parts[0], sem = parts[1];
        final subs = subjects
            .where((s) => (s.deptSemesters[dept] ?? []).contains(sem))
            .toList();
        for (final s in subs) {
          final jobs = <(bool, int)>[
            if (s.theory > 0) (false, s.theory),
            if (s.practical > 0) (true, s.practical),
          ];
          for (final (practical, count) in jobs) {
            var placed = 0;
            final blockSize = practical && s.block > 0 ? s.block : 1;
            var guard = 0;
            while (placed < count && guard++ < 500) {
              final len = (count - placed) >= blockSize ? blockSize : 1;
              var done = false;
              for (var day = 0; day < days.length && !done; day++) {
                for (var period = 0;
                    period + len <= periodsPerDay && !done;
                    period++) {
                  final teacher = pickTeacher(s);
                  final room = pickRoom(practical, s.lab);
                  if (room == null) break;
                  var free = true;
                  for (var k = 0; k < len; k++) {
                    final slot = '$day-${period + k}';
                    if (busyGroup.contains('$group@$slot') ||
                        busyRoom.contains('${room['id']}@$slot') ||
                        (teacher != null &&
                            busyTeacher.contains('$teacher@$slot'))) {
                      free = false;
                    }
                  }
                  if (!free) continue;
                  for (var k = 0; k < len; k++) {
                    final slot = '$day-${period + k}';
                    busyGroup.add('$group@$slot');
                    busyRoom.add('${room['id']}@$slot');
                    if (teacher != null) busyTeacher.add('$teacher@$slot');
                  }
                  if (teacher != null) {
                    teacherLoad[teacher] = (teacherLoad[teacher] ?? 0) + len;
                  }
                  entries.add({
                    'department': dept,
                    'semester': sem,
                    'subject': s.title,
                    'code': s.code,
                    'type': practical ? 'PRACTICAL' : 'THEORY',
                    'day': days[day],
                    'dayIndex': day,
                    'period': period + 1,
                    'length': len,
                    'room': '${room['room_number'] ?? room['id']}',
                    'teacher': teacher ?? '',
                  });
                  placed += len;
                  done = true;
                }
              }
              if (!done) break;
            }
            if (placed < count) {
              unplaced.add(
                  '$dept $sem ${s.code} ${s.title}: ${count - placed}টি বসানো যায়নি');
            }
          }
        }
      }

      await db.collection('routines').doc('latest').set({
        'entries': entries,
        'unplaced': unplaced,
        'published': true,
        'generated_at': FieldValue.serverTimestamp(),
      });
      setState(() => result =
          'সম্পন্ন: ${entries.length}টি ক্লাস বসানো হয়েছে।'
          '${unplaced.isEmpty ? '' : '\nবসানো যায়নি ${unplaced.length}টি (রুম/শিক্ষক কম থাকতে পারে)।'}');
    } catch (e) {
      setState(() => result = 'ব্যর্থ: $e');
    } finally {
      if (mounted) setState(() => generating = false);
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('রুটিন তৈরি')),
        body: Center(
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
              GestureDetector(
                onLongPress: generate,
                child: AnimatedBuilder(
                  animation: pulse,
                  builder: (_, child) => Transform.scale(
                      scale: generating ? 1 + pulse.value * 0.06 : 1,
                      child: child),
                  child: Container(
                    padding: const EdgeInsets.all(20),
                    decoration: BoxDecoration(
                      color: Theme.of(context).brightness == Brightness.dark
                          ? const Color(0xFF131D30) : Colors.white,
                      border: Border.all(color: Theme.of(context).brightness == Brightness.dark
                          ? const Color(0xFF27364F) : const Color(0xFFDCE4EF)),
                    ),
                    child: B64Image('assets/routine-generator-relax.webp.b64',
                        width: 200, height: 200, fit: BoxFit.contain),
                  ),
                ),
              ),
              const SizedBox(height: 24),
              Text(generating ? 'তৈরি হচ্ছে…' : 'ছবিটি চেপে ধরে রাখুন',
                  style: Theme.of(context).textTheme.titleMedium),
              if (result.isNotEmpty) ...[
                const SizedBox(height: 16),
                Text(result, textAlign: TextAlign.center),
              ],
            ]),
          ),
        ),
      );
}

class RoutineView extends StatelessWidget {
  final Profile profile;
  const RoutineView({super.key, required this.profile});
  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('রুটিন')),
        body: StreamBuilder<DocumentSnapshot<Map<String, dynamic>>>(
          stream: db.collection('routines').doc('latest').snapshots(),
          builder: (context, snap) {
            if (!snap.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            final data = snap.data!.data();
            if (data == null) {
              return const Center(child: Text('এখনো রুটিন তৈরি হয়নি'));
            }
            var entries = ((data['entries'] as List?) ?? [])
                .map((e) => Map<String, dynamic>.from(e as Map))
                .toList();
            if (!profile.isAdmin) {
              if (profile.isTeacher) {
                entries =
                    entries.where((e) => e['teacher'] == profile.email).toList();
              } else {
                entries = entries
                    .where((e) =>
                        e['department'] == profile.department &&
                        e['semester'] == profile.semester)
                    .toList();
              }
            }
            if (entries.isEmpty) {
              return const Center(child: Text('আপনার জন্য কোনো ক্লাস নেই'));
            }
            entries.sort((a, b) {
              final d = (a['dayIndex'] as int).compareTo(b['dayIndex'] as int);
              return d != 0
                  ? d
                  : (a['period'] as int).compareTo(b['period'] as int);
            });
            return ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: entries.length,
              itemBuilder: (_, i) {
                final e = entries[i];
                return Card(
                    child: ListTile(
                  leading: IconTile(Icons.schedule_outlined, const Color(0xFF5B4CAD), text: '${e['period']}'),
                  title: Text('${e['subject']} (${e['code']})',
                      style: const TextStyle(fontWeight: FontWeight.w600)),
                  subtitle: Text(
                      '${e['day']} • পিরিয়ড ${e['period']}${(e['length'] as int) > 1 ? '–${(e['period'] as int) + (e['length'] as int) - 1}' : ''}'
                      ' • রুম ${e['room']} • ${e['department']} ${e['semester']}'
                      '${(e['teacher'] as String).isEmpty ? '' : '\n${e['teacher']}'}'),
                  isThreeLine: (e['teacher'] as String).isNotEmpty,
                ));
              },
            );
          },
        ),
      );
}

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

const appVersion = '2.0.0';
FirebaseFirestore get db => FirebaseFirestore.instanceFor(
    app: Firebase.app(), databaseId: 'signinklass');

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await Firebase.initializeApp();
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
    Color(0xFF1877F2), Color(0xFF0E9F6E), Color(0xFF7C3AED),
    Color(0xFFE02424), Color(0xFFF59E0B), Color(0xFF0EA5E9),
  ];
  @override
  void initState() {
    super.initState();
    _mode = ThemeMode.values[widget.prefs.getInt('themeMode') ?? 0];
    _accent = accents[widget.prefs.getInt('accent') ?? 0];
  }

  void setTheme(ThemeMode m, Color a) {
    setState(() { _mode = m; _accent = a; });
    widget.prefs.setInt('themeMode', m.index);
    widget.prefs.setInt('accent', accents.indexOf(a));
  }

  ThemeData _theme(Brightness b) => ThemeData(
        useMaterial3: true,
        brightness: b,
        colorScheme: ColorScheme.fromSeed(seedColor: _accent, brightness: b),
        scaffoldBackgroundColor:
            b == Brightness.light ? const Color(0xFFF0F2F5) : null,
        cardTheme: CardThemeData(
          elevation: 0,
          shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(16),
              side: BorderSide(
                  color: b == Brightness.light
                      ? const Color(0xFFE4E6EB)
                      : const Color(0xFF3A3B3C))),
        ),
        inputDecorationTheme: InputDecorationTheme(
          filled: true,
          border: OutlineInputBorder(
              borderRadius: BorderRadius.circular(12),
              borderSide: BorderSide.none),
        ),
        filledButtonTheme: FilledButtonThemeData(
          style: FilledButton.styleFrom(
              minimumSize: const Size.fromHeight(50),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(12)),
              textStyle:
                  const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
        ),
      );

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
          if (user == null || user.email == null) return const WelcomeScreen();
          return FutureBuilder<DocumentSnapshot<Map<String, dynamic>>>(
            future: db.collection('users').doc(user.email!.toLowerCase()).get(),
            builder: (context, s) {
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
  const AuthBackground({super.key, required this.child});
  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    return Scaffold(
      body: Stack(fit: StackFit.expand, children: [
        B64Image(
            dark
                ? 'assets/login_bg_dark.webp.b64'
                : 'assets/login_bg_light.webp.b64',
            fit: BoxFit.cover),
        SafeArea(child: child),
      ]),
    );
  }
}

class WelcomeScreen extends StatelessWidget {
  const WelcomeScreen({super.key});
  @override
  Widget build(BuildContext context) => AuthBackground(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(children: [
            const Spacer(),
            const Text('Klass',
                style: TextStyle(
                    fontSize: 56,
                    fontWeight: FontWeight.w800,
                    color: Colors.white,
                    shadows: [Shadow(blurRadius: 12, color: Colors.black54)])),
            const Text('Mymensingh Polytechnic Institute',
                style: TextStyle(color: Colors.white, fontSize: 16)),
            const Spacer(),
            FilledButton(
                onPressed: () => Navigator.push(context,
                    MaterialPageRoute(builder: (_) => const LoginScreen())),
                child: const Text('লগইন')),
            const SizedBox(height: 12),
            OutlinedButton(
              style: OutlinedButton.styleFrom(
                  minimumSize: const Size.fromHeight(50),
                  foregroundColor: Colors.white,
                  side: const BorderSide(color: Colors.white),
                  shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12))),
              onPressed: () => Navigator.push(context,
                  MaterialPageRoute(builder: (_) => const SignUpScreen())),
              child: const Text('সাইন আপ'),
            ),
            const SizedBox(height: 24),
          ]),
        ),
      );
}

Future<void> googleSignIn(BuildContext context) async {
  try {
    final g = await GoogleSignIn().signIn();
    if (g == null) return;
    final auth = await g.authentication;
    await FirebaseAuth.instance.signInWithCredential(
        GoogleAuthProvider.credential(
            accessToken: auth.accessToken, idToken: auth.idToken));
    if (context.mounted) Navigator.popUntil(context, (r) => r.isFirst);
  } catch (e) {
    if (context.mounted) snack(context, 'Google sign-in ব্যর্থ: $e');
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
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: Card(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Column(mainAxisSize: MainAxisSize.min, children: [
                  Text(title,
                      style: Theme.of(context)
                          .textTheme
                          .headlineMedium
                          ?.copyWith(fontWeight: FontWeight.w700)),
                  const SizedBox(height: 20),
                  ...children,
                ]),
              ),
            ),
          ),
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
      if (mounted) snack(context, e.message ?? 'Login ব্যর্থ');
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
      if (mounted) snack(context, e.message ?? 'Sign up ব্যর্থ');
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => _AuthCard('সাইন আপ', [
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
        title: const Text('Klass',
            style: TextStyle(fontWeight: FontWeight.w800, fontSize: 26)),
        actions: [
          IconButton(
              icon: const Icon(Icons.notifications_outlined),
              onPressed: () => setState(() => tab = 2)),
        ],
      ),
      body: pages[tab],
      bottomNavigationBar: NavigationBar(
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
    );
  }
}

Future<void> checkUpdate(BuildContext context) async {
  try {
    final r = await http.get(Uri.parse(
        'https://api.github.com/repos/rofiqmpi/Klass/releases/latest'));
    if (r.statusCode != 200) return;
    final tag = (jsonDecode(r.body)['tag_name'] ?? '').toString();
    final latest = tag.replaceAll('v', '');
    if (latest.isEmpty || latest == appVersion) return;
    List<int> v(String s) =>
        s.split('.').map((e) => int.tryParse(e) ?? 0).toList();
    final a = v(latest), b = v(appVersion);
    var newer = false;
    for (var i = 0; i < 3; i++) {
      if (a[i] != b[i]) { newer = a[i] > b[i]; break; }
    }
    if (!newer || !context.mounted) return;
    showDialog(
        context: context,
        builder: (_) => AlertDialog(
              title: const Text('নতুন আপডেট'),
              content: Text('Klass $latest পাওয়া যাচ্ছে।'),
              actions: [
                TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: const Text('পরে')),
                FilledButton(
                    onPressed: () => launchUrl(
                        Uri.parse(
                            'https://github.com/rofiqmpi/Klass/releases/latest'),
                        mode: LaunchMode.externalApplication),
                    child: const Text('আপডেট')),
              ],
            ));
  } catch (_) {}
}

class Dashboard extends StatelessWidget {
  final Profile profile;
  const Dashboard({super.key, required this.profile});
  @override
  Widget build(BuildContext context) {
    final tiles = <(IconData, String, Widget)>[
      (Icons.menu_book_outlined, 'বিষয়সমূহ', const SubjectsScreen()),
      (Icons.meeting_room_outlined, 'রুম ও ল্যাব', RoomsScreen(profile: profile)),
      (Icons.people_outline, 'শিক্ষকবৃন্দ', TeachersScreen(profile: profile)),
      if (profile.isAdmin)
        (Icons.auto_awesome_outlined, 'রুটিন তৈরি', const GeneratorScreen()),
      (Icons.calendar_month_outlined, 'রুটিন', RoutineView(profile: profile)),
      (Icons.campaign_outlined, 'নোটিশ', Notices(profile: profile)),
    ];
    return ListView(padding: const EdgeInsets.all(16), children: [
      Card(
          child: ListTile(
        leading: CircleAvatar(
            child: Text(profile.name.isEmpty
                ? 'K'
                : profile.name.characters.first.toUpperCase())),
        title: Text(profile.name,
            style: const TextStyle(fontWeight: FontWeight.w700)),
        subtitle: Text(
            '${profile.category} • ${profile.department} ${profile.semester}'),
      )),
      const SizedBox(height: 16),
      GridView.count(
        crossAxisCount: 3,
        shrinkWrap: true,
        physics: const NeverScrollableScrollPhysics(),
        mainAxisSpacing: 12,
        crossAxisSpacing: 12,
        children: tiles
            .map((t) => Card(
                  child: InkWell(
                    borderRadius: BorderRadius.circular(16),
                    onTap: () => Navigator.push(context,
                        MaterialPageRoute(builder: (_) => t.$3)),
                    child: Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Icon(t.$1,
                              size: 34,
                              color: Theme.of(context).colorScheme.primary),
                          const SizedBox(height: 8),
                          Text(t.$2, textAlign: TextAlign.center),
                        ]),
                  ),
                ))
            .toList(),
      ),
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
                leading: const Icon(Icons.info_outline),
                title: const Text('সংস্করণ'),
                trailing: Text(appVersion)),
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
                  child: CircleAvatar(
                    radius: 24,
                    backgroundColor: c,
                    child: accent == c
                        ? const Icon(Icons.check, color: Colors.white)
                        : null,
                  ),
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
                    return Card(
                        child: ListTile(
                      leading: CircleAvatar(child: Text(s.code.substring(0, 2))),
                      title: Text(s.title,
                          style: const TextStyle(fontWeight: FontWeight.w600)),
                      subtitle: Text(
                          '${s.code} • থিওরি ${s.theory} • প্র্যাকটিক্যাল ${s.practical}'
                          '${s.lab.isEmpty ? '' : ' • ${s.lab} ল্যাব'}'),
                    ));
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
                  leading: Icon(d['room_type'] == 'LAB'
                      ? Icons.science_outlined
                      : Icons.meeting_room_outlined),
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
                  leading: CircleAvatar(
                      child: Text((d['name'] ?? 'T').toString().characters.first)),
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
                  leading: const Icon(Icons.campaign_outlined),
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
                      shape: BoxShape.circle,
                      color: Theme.of(context)
                          .colorScheme
                          .primaryContainer
                          .withValues(alpha: 0.6),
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
                  leading: CircleAvatar(child: Text('${e['period']}')),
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

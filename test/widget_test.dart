import 'package:flutter_test/flutter_test.dart';
import 'package:klass/main.dart';
void main() {
  test('update version compare', () {
    expect(isNewerVersion('2.0.7', '2.0.6'), isTrue);
    expect(isNewerVersion('v2.1.0', '2.0.9'), isTrue);
    expect(isNewerVersion('2.0.6', '2.0.6'), isFalse);
    expect(isNewerVersion('2.0.5', '2.0.6'), isFalse);
    expect(isNewerVersion('3.0.0', '2.9.9'), isTrue);
  });
}

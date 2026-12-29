import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:olive_disease_mobile/core/network/dio_client.dart';
import 'package:olive_disease_mobile/core/security/token_storage.dart';
import 'package:olive_disease_mobile/core/theme/app_theme.dart';
import 'package:olive_disease_mobile/core/widgets/smart_olive_logo.dart';
import 'package:olive_disease_mobile/features/alerts/data/alert_repository.dart';
import 'package:olive_disease_mobile/features/authentication/domain/user_model.dart';
import 'package:olive_disease_mobile/features/authentication/presentation/login_screen.dart';
import 'package:olive_disease_mobile/features/authentication/presentation/register_screen.dart';
import 'package:olive_disease_mobile/features/diagnosis/domain/diagnosis_model.dart';

class _InMemoryTokenStorage implements TokenStorage {
  String? _access;
  String? _refresh;

  @override
  Future<void> clear() async {
    _access = null;
    _refresh = null;
  }

  @override
  Future<String?> getAccessToken() async => _access;

  @override
  Future<String?> getRefreshToken() async => _refresh;

  @override
  Future<void> saveTokens({required String accessToken, required String refreshToken}) async {
    _access = accessToken;
    _refresh = refreshToken;
  }
}

void main() {
  testWidgets('LoginScreen renders SmartOlive branding and validates empty fields', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [tokenStorageProvider.overrideWithValue(_InMemoryTokenStorage())],
        child: MaterialApp(
          theme: AppTheme.light(),
          home: const LoginScreen(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.byType(SmartOliveLogo), findsOneWidget);
    expect(find.text('Se connecter'), findsOneWidget);

    await tester.tap(find.text('Se connecter'));
    await tester.pump();

    expect(find.text('Email invalide'), findsOneWidget);
    expect(find.text('Mot de passe requis'), findsOneWidget);
  });

  test('Disease French label mapping covers all 7 olive classes', () {
    expect(oliveDiseaseCodes.length, 7);
    for (final code in oliveDiseaseCodes) {
      expect(diseaseLabelFr(code), isNotEmpty);
      expect(diseaseLabelFr(code), isNot('Indéterminé'));
    }
  });

  test('UserProfile role helpers distinguish farmer, agronomist and admin', () {
    final agro = UserProfile.fromJson({
      'id': 'u1',
      'fullName': 'Dr. Salma',
      'email': 'salma@olive.ma',
      'role': 'ROLE_AGRONOMIST',
      'enabled': true,
    });
    expect(agro.isAgronomist, isTrue);
    expect(agro.isFarmer, isFalse);
    expect(agro.roleDisplayFr, 'Agronome');
  });

  test('DiagnosisModel identifies ABSTAINED and CONFIRMED states', () {
    final abstained = DiagnosisModel.fromJson({
      'id': 'd1',
      'imageId': 'i1',
      'status': 'ABSTAINED',
      'primaryDisease': 'peacock_spot',
      'calibratedConfidence': 0.35,
      'calibrated': false,
      'detections': [],
    });
    expect(abstained.isAbstained, isTrue);
    expect(abstained.isConfirmed, isFalse);
  });

  testWidgets('RegisterScreen validates farmer registration form fields', (tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [tokenStorageProvider.overrideWithValue(_InMemoryTokenStorage())],
        child: MaterialApp(
          theme: AppTheme.light(),
          home: const RegisterScreen(),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Inscription Agriculteur'), findsOneWidget);
    await tester.tap(find.text('Créer mon compte'));
    await tester.pump();

    expect(find.text('Nom requis (min. 2 caractères)'), findsOneWidget);
    expect(find.text('Email invalide'), findsOneWidget);
    expect(find.text('Minimum 8 caractères'), findsOneWidget);
  });

  test('AlertModel parses confirmed phytosanitary alert payload', () {
    final alert = AlertModel.fromJson({
      'id': 'a1',
      'diagnosisId': 'd1',
      'disease': 'peacock_spot',
      'priorityScore': 0.65,
      'priorityLevel': 'CRITICAL',
      'status': 'ACTIVE',
      'agronomistComment': 'Traitement recommandé',
    });
    expect(alert.priorityLevel, 'CRITICAL');
    expect(alert.status, 'ACTIVE');
    expect(alert.disease, 'peacock_spot');
  });
}

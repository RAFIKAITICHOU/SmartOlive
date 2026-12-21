class UserProfile {
  final String id;
  final String fullName;
  final String email;
  final String role;
  final bool enabled;
  final String? createdAt;

  const UserProfile({
    required this.id,
    required this.fullName,
    required this.email,
    required this.role,
    required this.enabled,
    this.createdAt,
  });

  bool get isFarmer => role == 'ROLE_FARMER';
  bool get isAgronomist => role == 'ROLE_AGRONOMIST';
  bool get isAdmin => role == 'ROLE_ADMIN';

  String get roleDisplayFr {
    if (isAdmin) return 'Administrateur';
    if (isAgronomist) return 'Agronome';
    return 'Agriculteur';
  }

  factory UserProfile.fromJson(Map<String, dynamic> json) {
    return UserProfile(
      id: json['id'].toString(),
      fullName: (json['fullName'] ?? '') as String,
      email: (json['email'] ?? '') as String,
      role: (json['role'] ?? 'ROLE_FARMER') as String,
      enabled: (json['enabled'] ?? true) as bool,
      createdAt: json['createdAt']?.toString(),
    );
  }
}

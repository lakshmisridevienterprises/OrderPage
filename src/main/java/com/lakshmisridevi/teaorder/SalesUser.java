package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;

@Entity
@Table(name = "sales_users", uniqueConstraints = @UniqueConstraint(columnNames = "username"))
class SalesUser {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
  @Column(nullable = false, length = 50) String username;
  @Column(name = "password_hash", nullable = false) String passwordHash;
  // Null denotes an existing account that has not yet been migrated to team access.
  @Column(name = "team_role", length = 50) String teamRole;
  @Column(name = "team_role_id") Long teamRoleId;
  @Column(name = "allowed_modules", length = 500) String allowedModules;
  @Column(name = "account_enabled") Boolean accountEnabled;
  protected SalesUser() {}
  SalesUser(String username, String passwordHash) { this.username = username; this.passwordHash = passwordHash; }
}



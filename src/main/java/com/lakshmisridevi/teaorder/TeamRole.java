package com.lakshmisridevi.teaorder;

import jakarta.persistence.*;

@Entity
@Table(name="team_roles",uniqueConstraints=@UniqueConstraint(columnNames="normalized_name"))
class TeamRole {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
  @Column(nullable=false,length=50) String name;
  @Column(name="normalized_name",nullable=false,length=50) String normalizedName;
  @Column(name="allowed_modules",nullable=false,length=500) String allowedModules;
  protected TeamRole() {}
}


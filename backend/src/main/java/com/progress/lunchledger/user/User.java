package com.progress.lunchledger.user;

import com.progress.lunchledger.common.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String username;

    @Column(nullable = false)
    private String email;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    /** Null for accounts created only through OAuth. */
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "avatar_url", length = 1024)
    private String avatarUrl;

    /** Whether friends' lunches, payments and handovers that involve this user are emailed to them. */
    @Column(name = "activity_emails", nullable = false)
    private boolean activityEmails = true;

    /** Part of every token; bumping it signs the user out everywhere (see JwtService). */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    /** Makes every token issued so far stop working. */
    public void revokeTokens() {
        tokenVersion++;
    }
}

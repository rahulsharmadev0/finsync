package com.finsync.bsync_atm.zk;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import java.util.Arrays;
import java.util.Collection;

public class AtmUser extends User {

    AtmUser(String username, String password, boolean enabled, boolean accountNonExpired, boolean credentialsNonExpired,
            boolean accountNonLocked, Collection<? extends GrantedAuthority> authorities) {
        super(username, password, enabled, accountNonExpired, credentialsNonExpired, accountNonLocked, authorities);
    }

    public AtmUser(String username, String password, String[] roles) {
        super(username, password, true, true, true, true, toAuthorities(roles));
    }

    static private Collection<? extends GrantedAuthority> toAuthorities(String[] roles) {
        return Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList();
    }
}

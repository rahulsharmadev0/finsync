package com.finsync.bsync_atm.zk;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class AtmUserDetailsService implements UserDetailsService {

    /**
     * Store user credentials (not the UserDetails objects).
     * We create fresh AtmUser instances on each loadUserByUsername call
     * to avoid Spring Security caching/state issues.
     */
    private static final Map<String, UserCredentials> USER_CREDENTIALS = new HashMap<>();

    private static void add(String username, String password, String[] roles) {
        USER_CREDENTIALS.put(username, new UserCredentials(username, password, roles));
    }

    static {
        add("rahul", "123", new String[] { "ROLE_ENGINEER" });
        add("raju", "123", new String[] { "ROLE_ENGINEER" });
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {
        UserCredentials creds = USER_CREDENTIALS.get(username);
        System.out.println("Loading user: " + username);
        if (creds == null) {
            throw new UsernameNotFoundException("User not found: " + username);
        }
        // Return a FRESH AtmUser instance every time to avoid state caching issues
        return new AtmUser(creds.username, creds.password, creds.roles);
    }

    /**
     * Simple holder for user credentials.
     */
    private static class UserCredentials {
        final String username;
        final String password;
        final String[] roles;

        UserCredentials(String username, String password, String[] roles) {
            this.username = username;
            this.password = password;
            this.roles = roles;
        }
    }
}
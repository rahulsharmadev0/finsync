package com.finsync.bsync_atm.zk;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class AtmUserDetailsService implements UserDetailsService {

    private static final Map<String, AtmUser> USERS = new HashMap<String, AtmUser>();

    private static void add(AtmUser mu) {
        USERS.put(mu.getUsername(), mu);
    }

    static {
        add(new AtmUser("rahul", "202cb962ac59075b964b07152d234b70", //123 - MD5
                new String[] { "ROLE_ENGINEER" }));

        add(new AtmUser("raju", "202cb962ac59075b964b07152d234b70", //123 - MD5
                new String[] { "ROLE_ENGINEER" }));
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {
        AtmUser user = USERS.get(username);
        System.out.println("Loading user: " + username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found: " + username);
        }
        return user;
    }
}
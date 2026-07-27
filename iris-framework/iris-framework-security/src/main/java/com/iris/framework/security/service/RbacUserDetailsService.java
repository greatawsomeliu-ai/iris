package com.iris.framework.security.service;

import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacAuthorityMapper;
import com.iris.framework.security.rbac.RbacUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;

@RequiredArgsConstructor
public class RbacUserDetailsService implements UserDetailsService {
    private final SecurityUserContextService securityUserContextService;

    @Override
    public RbacUserDetails loadUserByUsername(String username) {
        LoginUser currentUser = securityUserContextService.getCurrentUser();
        if (currentUser == null || !username.equals(currentUser.getUsername())) {
            return new RbacUserDetails(username, "", java.util.List.of(), false);
        }
        return new RbacUserDetails(
                currentUser.getUsername(),
                "",
                RbacAuthorityMapper.toAuthorities(currentUser.getRoles(), currentUser.getPermissions()),
                true);
    }
}

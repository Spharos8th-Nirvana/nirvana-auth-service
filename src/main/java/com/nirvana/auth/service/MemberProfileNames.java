package com.nirvana.auth.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface MemberProfileNames {
    Map<UUID, String> findNames(List<UUID> userUuids);
}

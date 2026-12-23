package com.byteforge.setorabackend.notification.preference;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.notification.NotificationKind;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The email/SMS checkboxes per kind. Only saved values are stored; the rest use the channel default. */
@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;

    private record Key(NotificationKind kind, DeliveryChannel channel) {}

    @Transactional(readOnly = true)
    public List<NotificationPreferenceDto> getPreferences(int userId) {
        Map<Key, NotificationPreference> saved = savedPreferences(userId);

        List<NotificationPreferenceDto> result = new ArrayList<>();
        for (NotificationKind kind : NotificationKind.values()) {
            for (DeliveryChannel channel : DeliveryChannel.values()) {
                result.add(new NotificationPreferenceDto(kind, channel, isEnabled(saved, kind, channel)));
            }
        }
        return result;
    }

    @Transactional
    public List<NotificationPreferenceDto> updatePreferences(int userId, List<NotificationPreferenceDto> changes) {
        if (changes == null) {
            throw new InvalidInputException("Preferences are required");
        }

        Map<Key, NotificationPreference> saved = savedPreferences(userId);

        for (NotificationPreferenceDto change : changes) {
            if (change == null || change.kind() == null || change.channel() == null) {
                throw new InvalidInputException("Each preference needs a kind and a channel");
            }

            NotificationPreference preference = saved.get(new Key(change.kind(), change.channel()));
            if (preference == null) {
                preference = new NotificationPreference();
                preference.setUserId(userId);
                preference.setKind(change.kind());
                preference.setChannel(change.channel());
            }
            preference.setEnabled(change.enabled());
            preferenceRepository.save(preference);
        }

        return getPreferences(userId);
    }

    // a guest (null user) has no saved preferences and gets the defaults
    @Transactional(readOnly = true)
    public Set<DeliveryChannel> enabledDeliveries(Integer userId, NotificationKind kind) {
        Map<Key, NotificationPreference> saved = userId == null ? Map.of() : savedPreferences(userId);

        Set<DeliveryChannel> enabled = EnumSet.noneOf(DeliveryChannel.class);
        for (DeliveryChannel channel : DeliveryChannel.values()) {
            if (isEnabled(saved, kind, channel)) {
                enabled.add(channel);
            }
        }
        return enabled;
    }

    private Map<Key, NotificationPreference> savedPreferences(int userId) {
        return preferenceRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(p -> new Key(p.getKind(), p.getChannel()), Function.identity()));
    }

    private boolean isEnabled(Map<Key, NotificationPreference> saved, NotificationKind kind, DeliveryChannel channel) {
        NotificationPreference preference = saved.get(new Key(kind, channel));
        return preference != null ? preference.isEnabled() : channel.isEnabledByDefault() && kind.isExternalByDefault();
    }
}

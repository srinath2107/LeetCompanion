from rest_framework import serializers
from .models import UserSession, AppAccessLog, UserProfile

class UserProfileSerializer(serializers.ModelSerializer):
    # Map incoming camelCase JSON fields to snake_case Django model fields
    firebaseUid = serializers.CharField(source='firebase_uid', required=False, allow_null=True, allow_blank=True)
    capabilityTier = serializers.CharField(source='capability_tier', required=False, allow_null=True, allow_blank=True)
    notificationWindow = serializers.CharField(source='notification_window', required=False, allow_null=True, allow_blank=True)
    fcmToken = serializers.CharField(source='fcm_token', required=False, allow_null=True, allow_blank=True)
    globalRanking = serializers.IntegerField(source='global_ranking', required=False, allow_null=True)
    totalSolved = serializers.IntegerField(source='total_solved', required=False, allow_null=True)
    isLoggedIn = serializers.BooleanField(source='is_logged_in', required=False, allow_null=True)
    isNotificationEnabled = serializers.BooleanField(source='is_notification_enabled', required=False, allow_null=True)

    class Meta:
        model = UserProfile
        fields = [
            'id', 'username', 'email', 'firebaseUid', 'timezone',
            'capabilityTier', 'notificationWindow', 'fcmToken',
            'globalRanking', 'totalSolved', 'isLoggedIn', 'isNotificationEnabled'
        ]
        
class UserSessionSerializer(serializers.ModelSerializer):
    # Map snake_case to camelCase variables expected by Moshi
    capabilityTier = serializers.CharField(source='capability_tier', required=False, allow_null=True, allow_blank=True)
    notificationWindow = serializers.CharField(source='notification_window', required=False, allow_null=True, allow_blank=True)
    fcmToken = serializers.CharField(source='fcm_token', required=False, allow_null=True, allow_blank=True)
    globalRanking = serializers.IntegerField(source='global_ranking', required=False, allow_null=True)
    totalSolved = serializers.IntegerField(source='total_solved', required=False, allow_null=True)
    isLoggedIn = serializers.BooleanField(source='is_logged_in', required=False, allow_null=True)
    isNotificationEnabled = serializers.BooleanField(source='is_notification_enabled', required=False, allow_null=True)

    class Meta:
        model = UserSession
        fields = [
            'id', 'username', 'timezone', 'capabilityTier', 
            'notificationWindow', 'fcmToken', 'globalRanking', 
            'totalSolved', 'isLoggedIn', 'isNotificationEnabled'
        ]

class AppAccessLogSerializer(serializers.ModelSerializer):
    loginType = serializers.CharField(source='login_type')
    dateString = serializers.CharField(source='date_string')

    class Meta:
        model = AppAccessLog
        fields = ['id', 'username', 'loginType', 'timestamp', 'dateString']

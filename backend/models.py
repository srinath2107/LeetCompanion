from django.db import models

class UserProfile(models.Model):
    username = models.CharField(max_length=150, unique=True)
    email = models.EmailField(null=True, blank=True)
    firebase_uid = models.CharField(max_length=255, null=True, blank=True)
    timezone = models.CharField(max_length=100, default='Asia/Kolkata')
    capability_tier = models.CharField(max_length=50, default='INTERMEDIATE')
    notification_window = models.CharField(max_length=50, default='EVENING')
    fcm_token = models.CharField(max_length=255, blank=True, default='')
    global_ranking = models.IntegerField(default=0)
    total_solved = models.IntegerField(default=0)
    is_logged_in = models.BooleanField(default=False)
    is_notification_enabled = models.BooleanField(default=True)

    def __str__(self):
        return self.username

class UserSession(models.Model):
    username = models.CharField(max_length=150, unique=True)
    timezone = models.CharField(max_length=100, default='Asia/Kolkata')
    capability_tier = models.CharField(max_length=50, default='INTERMEDIATE')
    notification_window = models.CharField(max_length=50, default='EVENING')
    fcm_token = models.CharField(max_length=255, blank=True, default='')
    global_ranking = models.IntegerField(default=0)
    total_solved = models.IntegerField(default=0)
    is_logged_in = models.BooleanField(default=False)
    is_notification_enabled = models.BooleanField(default=True)

    def __str__(self):
        return self.username

class AppAccessLog(models.Model):
    username = models.CharField(max_length=150)
    login_type = models.CharField(max_length=50, default='Username')
    timestamp = models.BigIntegerField()
    date_string = models.CharField(max_length=100)

    def __str__(self):
        return f"{self.username} - {self.login_type} at {self.date_string}"

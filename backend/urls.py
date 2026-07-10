from django.urls import path
from . import views

urlpatterns = [
    path('login', views.login_user, name='login_user'),
    path('users', views.register_user, name='register_user'),
    path('users/by-email/<str:email>', views.get_user_by_email, name='get_user_by_email'),
    path('users/<str:username>', views.user_profile_detail, name='user_profile_detail'),
    path('login-history', views.get_login_history, name='get_login_history'),
]

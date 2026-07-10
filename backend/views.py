import time
from rest_framework.decorators import api_view
from rest_framework.response import Response
from rest_framework import status
from django.utils import timezone
from .models import UserSession, AppAccessLog, UserProfile
from .serializers import UserSessionSerializer, AppAccessLogSerializer, UserProfileSerializer

@api_view(['POST'])
def login_user(api_request):
    """
    POST /api/login
    Receives LoginRequest and registers/logs session access history.
    """
    data = api_request.data
    username = data.get('username')
    login_type = data.get('loginType', 'Username')
    
    # Get or create the User Session
    session, created = UserSession.objects.get_or_create(
        username=username,
        defaults={'is_logged_in': True}
    )
    if not created:
        session.is_logged_in = True
        session.save()

    # Create an access/login history entry
    now = timezone.now()
    formatted_date = now.strftime('%Y-%m-%d %H:%M:%S')
    AppAccessLog.objects.create(
        username=username,
        login_type=login_type,
        timestamp=int(time.time() * 1000),
        date_string=formatted_date
    )

    serializer = UserSessionSerializer(session)
    return Response(serializer.data, status=status.HTTP_200_OK)

@api_view(['POST'])
def register_user(request):
    """
    POST /api/users
    Registers a new user profile or returns and updates an existing one.
    """
    username = request.data.get('username')
    if not username:
        return Response({"error": "Username is required"}, status=status.HTTP_400_BAD_REQUEST)

    # Fetch existing profile or create a new one
    user_profile, created = UserProfile.objects.get_or_create(username=username)
    
    # Save/update any incoming payload fields
    serializer = UserProfileSerializer(user_profile, data=request.data, partial=True)
    if serializer.is_valid():
        serializer.save()
        return Response(serializer.data, status=status.HTTP_201_CREATED if created else status.HTTP_200_OK)
    return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

@api_view(['GET', 'PUT', 'PATCH'])
def user_profile_detail(request, username):
    """
    GET, PUT, PATCH /api/users/<username>
    """
    try:
        user_profile = UserProfile.objects.get(username=username)
    except UserProfile.DoesNotExist:
        return Response({"error": "User profile not found"}, status=status.HTTP_404_NOT_FOUND)

    if request.method == 'GET':
        serializer = UserProfileSerializer(user_profile)
        return Response(serializer.data)

    elif request.method in ['PUT', 'PATCH']:
        # partial=True allows partial updates (ideal for patching profile details)
        serializer = UserProfileSerializer(user_profile, data=request.data, partial=True)
        if serializer.is_valid():
            serializer.save()
            return Response(serializer.data)
        return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

@api_view(['GET'])
def get_user_profile(api_request, username):
    """
    GET /api/users/<username>
    """
    try:
        session = UserSession.objects.get(username=username)
        serializer = UserSessionSerializer(session)
        return Response(serializer.data, status=status.HTTP_200_OK)
    except UserSession.DoesNotExist:
        return Response({"error": "User profile not found"}, status=status.HTTP_404_NOT_FOUND)

@api_view(['GET'])
def get_user_by_email(request, email):
    """
    GET /api/users/by-email/<email>
    Finds a user profile by email.
    """
    if not email:
        return Response({"error": "Email is required"}, status=status.HTTP_400_BAD_REQUEST)
    
    user_profile = UserProfile.objects.filter(email=email).first()
    if user_profile:
        serializer = UserProfileSerializer(user_profile)
        return Response(serializer.data, status=status.HTTP_200_OK)
    else:
        return Response({"error": "User with this email not found"}, status=status.HTTP_404_NOT_FOUND)

@api_view(['GET'])
def get_login_history(api_request):
    """
    GET /api/login-history
    """
    logs = AppAccessLog.objects.all().order_by('-timestamp')
    serializer = AppAccessLogSerializer(logs, many=True)
    return Response(serializer.data, status=status.HTTP_200_OK)

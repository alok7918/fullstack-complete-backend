package com.example.service;



import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.model.User;
import com.example.repository.UserRepository;
import com.example.util.EmailServicereg;
import com.example.util.OTPUtil;
import com.example.util.PhoneService;

import java.util.concurrent.TimeUnit;

@Service
public class RegistrationService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private EmailServicereg emailService;

    @Autowired
    private PhoneService phoneService;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    

    public void registerUser(User user){
        // Encode password before saving
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        
        user.setStatus("PENDING");
        userRepository.save(user);

        // Generate OTPs
        String emailOtp = OTPUtil.generateOTP();
        String phoneOtp = OTPUtil.generateOTP();

        String formattedPhone = user.getPhone().startsWith("+") ? user.getPhone() : "+91" + user.getPhone();
//        redisTemplate.opsForValue().set("phone_otp:" + formattedPhone, phoneOtp, 5, TimeUnit.MINUTES);
//        phoneService.sendOTP(formattedPhone, phoneOtp);


        // Store in Redis TTL 5 min
        redisTemplate.opsForValue().set("email_otp:" + user.getEmail(), emailOtp, 15, TimeUnit.MINUTES);
        redisTemplate.opsForValue().set("phone_otp:" + formattedPhone, phoneOtp, 15, TimeUnit.MINUTES);
     
        // Send OTPs
        emailService.sendEmail(user.getEmail(), "Verify your email OTP", "Your OTP: " + emailOtp);
        phoneService.sendOTP(formattedPhone, phoneOtp);

        System.out.println("Phone OTP stored in Redis: " + phoneOtp + " for key: phone_otp:" + formattedPhone);
    }


    public boolean verifyEmailOTP(String email, String otp){
        String key = "email_otp:" + email;
        String redisOtp = redisTemplate.opsForValue().get(key);
        if(redisOtp != null && redisOtp.equals(otp)){
            redisTemplate.delete(key);
            User user = userRepository.findByEmail(email).orElseThrow();
            user.setEmailVerified(true);
            activateIfReady(user);
            userRepository.save(user);
            return true;
        }
        return false;
    }

    public boolean verifyPhoneOTP(String phone, String otp){
        // Normalize phone to match Redis key
        String formattedPhone = phone.startsWith("+") ? phone : "+91" + phone;
        String key = "phone_otp:" + formattedPhone;

        String redisOtp = redisTemplate.opsForValue().get(key);
        System.out.println("Redis OTP=" + redisOtp + ", Provided OTP=" + otp); // debug

        if(redisOtp != null && redisOtp.trim().equals(otp.trim())){
            // Delete OTP from Redis
            redisTemplate.delete(key);

            // Use formattedPhone directly since DB stores +91
            User user = userRepository.findByPhone(formattedPhone).orElseThrow();
            user.setPhoneVerified(true);
            activateIfReady(user);
            userRepository.save(user);
            return true;
        }

        return false;
    }



    private void activateIfReady(User user){
        if(user.isEmailVerified() && user.isPhoneVerified()){
            user.setStatus("ACTIVE");
        }
    }
}

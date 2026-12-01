package com.encore.common.config;

import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * App poori tarah ready hone pe ek summary line log krta hai: konsa profile
 * aur konsi important config chal rhi hai, Production mein galat config
 * pakadne ke liye ye bhaut important hai.
 */

@Component //Spring is class ka ek object(bean)banayega, kyuki component scan ise com.encore.* mein dhoondh lega.
class StartupInfoLogger { //package-private: is class ko bahar kisi ko use nhi karna

    //'static final': poori class ke liye ek hi logger, jo kabhi badlega nhi.
    // Logger ka naam class ka nam hota hai, isliye log mein dikhega kaha se aya.
    private static final Logger log = LoggerFactory.getLogger(StartupInfoLogger.class);

    //'final': constructor mein ek baar set hone ke baad badal nhi sakte
    private final EncoreProperties props;
    private final Environment env;  //Spring ka object: active profiles, properties


    //Constructor Injection: Spring dekhta hai ki in 2 cheezon ki zarurat hai,
    // aur apne container se dono de deta hai. Single Constructor pe @Autowired ki jarurat nhi.
    StartupInfoLogger(EncoreProperties props, Environment env){
        this.props = props;
        this.env =  env;
        
    }


    /** Event Listener: Spring jab ApplicationReadyEvent 'publish' karega(app poori)
     * tarha start, Tomcat ready), tab ye method apne aap call hoga.
     */
    @EventListener(ApplicationReadyEvent.class)
    void logStartupinfo(){
        //Agar koi profile explicitly active hai to woh, warna default mein(dev).
        //'condition ? a : b'
        String[] profiles = env.getActiveProfiles().length > 0
        ? env.getActiveProfiles()
        : env.getDefaultProfiles();

    // {} = placeholder. SLF4J values ko order mein bharta hai.
    // String concatenation se better hai, kyunki log level band ho
    // toh string banti hi nhi 
    log.info("Encore Ready | profiles={} | frontendUrl={} | hold= {} (max {} seats)",
        Arrays.toString(profiles),
        props.frontendUrl(),
        props.hold().duration(),
        props.hold().maxSeats());
    }
}
